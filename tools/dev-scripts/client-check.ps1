# Abre o cliente de dev de forma LEVE, espera carregar, deixa aberto alguns segundos e FECHA com certeza.
# Uso: client-check.ps1 [-Seconds 15] [-Timeout 300] [-World nome_do_mundo_em_run\saves] [-Render 4 (distância de renderização; mais para prints)] [-Graphics 0/1/2 (rápido/bonito/fabuloso)] [-Fps 30] [-GuiScale 2] [-Window 1920x1080]
#
# - Gráficos no mínimo (distância 4, 30 FPS, gráficos rápidos, som mudo) só durante o teste; o options.txt original volta no fim.
# - Fecha pedindo para a janela fechar (o jogo salva e sai); se não sair em 20 s, mata a árvore de processos.
# - Um "vigia" separado mata tudo depois de Timeout + 60 s mesmo se este script for interrompido (janela órfã nunca mais).
# - Mostra no fim os avisos/erros do log que citam o mod_id e se houve crash.
# Use um mundo PEQUENO em -World (mundo grande copiado deixou o carregamento lento da outra vez).
param([int]$Seconds = 15, [int]$Timeout = 300, [string]$World = '', [int]$Render = 4, [int]$Graphics = 0, [int]$Fps = 30, [string]$GuiScale = '', [string]$Window = '')
try { & "$PSScriptRoot\status.ps1" -Detail 'abrindo o Minecraft para os prints' -IfRunning } catch { }
. (Join-Path $PSScriptRoot 'project.ps1')
$leaf = Split-Path $ProjRoot -Leaf

$root = (Resolve-Path "$PSScriptRoot\..\..").Path
$run = Join-Path $root 'run'
$opt = Join-Path $run 'options.txt'
$backup = "$opt.bak-clientcheck"
$log = Join-Path $run 'logs\latest.log'
$start = Get-Date

function Get-DevJava {
    # só os java deste projeto criados depois do início deste teste
    Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object {
        $_.CommandLine -like "*$leaf*" -and $_.CreationDate -ge $start.AddSeconds(-2)
    }
}

# 1) gráficos leves (com backup)
if (Test-Path $opt) {
    Copy-Item $opt $backup -Force
    $low = @{ renderDistance = "$Render"; simulationDistance = '5'; maxFps = "$Fps"; graphicsMode = "$Graphics"; enableVsync = 'false';
              soundCategory_master = '0.0'; particles = '1'; entityDistanceScaling = '0.5'; pauseOnLostFocus = 'false' }
    if ($GuiScale) { $low['guiScale'] = $GuiScale }
    $lines = Get-Content $opt | ForEach-Object {
        $k = ($_ -split ':', 2)[0]
        if ($low.ContainsKey($k)) { "${k}:$($low[$k])" } else { $_ }
    }
    [IO.File]::WriteAllLines($opt, $lines, (New-Object Text.UTF8Encoding $false))
}

# 2) vigia independente: mata tudo se passar do tempo, mesmo que este script morra
$startTicks = $start.ToUniversalTime().Ticks
$watch = @"
Start-Sleep -Seconds $($Timeout + 60)
`$t0 = [DateTime]::new($startTicks, 'Utc').ToLocalTime().AddSeconds(-2)
Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object { `$_.CommandLine -like '*$leaf*' -and `$_.CreationDate -ge `$t0 } | ForEach-Object { taskkill /T /F /PID `$_.ProcessId | Out-Null }
if (Test-Path '$backup') { Move-Item '$backup' '$opt' -Force }
"@
# -EncodedCommand: o caminho do projeto tem espaços, e o Start-Process não põe aspas sozinho
$encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($watch))
$watcher = Start-Process powershell -ArgumentList '-NoProfile', '-WindowStyle', 'Hidden', '-EncodedCommand', $encoded -WindowStyle Hidden -PassThru

# 3) abre o cliente (gradle sem daemon; mundo opcional via WW_QUICKPLAY, lido no build.gradle)
if ($World) { $env:WW_QUICKPLAY = $World } else { Remove-Item Env:WW_QUICKPLAY -ErrorAction SilentlyContinue }
if ($Window) { $env:WW_WINDOW = $Window } else { Remove-Item Env:WW_WINDOW -ErrorAction SilentlyContinue }
$gradle = Start-Process powershell -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$PSScriptRoot\gw.ps1`"", 'runClient', '--no-daemon' `
    -WindowStyle Hidden -PassThru

# 4) espera carregar (menu ou entrar no mundo) ou crashar
$ready = $false; $crashed = $false
$marker = if ($World) { 'logged in with entity id' } else { 'Sound engine started' }
while (((Get-Date) - $start).TotalSeconds -lt $Timeout) {
    Start-Sleep -Seconds 3
    if ((Test-Path $log) -and (Get-Item $log).LastWriteTime -ge $start) {
        $text = Get-Content $log -Raw -ErrorAction SilentlyContinue
        if ($text -match 'Minecraft Crash Report|Crash report saved|Preparing crash report') { $crashed = $true; break }
        if ($text -match [regex]::Escape($marker)) { $ready = $true; break }
    }
    if ($gradle.HasExited) { break }
}
$loadSecs = [int]((Get-Date) - $start).TotalSeconds
if ($ready) { Start-Sleep -Seconds $Seconds }

# 5) fecha: primeiro pede para a janela fechar, depois força
foreach ($p in Get-DevJava) {
    $proc = Get-Process -Id $p.ProcessId -ErrorAction SilentlyContinue
    if ($proc -and $proc.MainWindowHandle -ne 0) { $proc.CloseMainWindow() | Out-Null }
}
$deadline = (Get-Date).AddSeconds(20)
while ((Get-DevJava) -and (Get-Date) -lt $deadline) { Start-Sleep -Seconds 1 }
foreach ($p in Get-DevJava) { taskkill /T /F /PID $p.ProcessId | Out-Null }
if (-not $gradle.HasExited) { taskkill /T /F /PID $gradle.Id | Out-Null }
Stop-Process -Id $watcher.Id -Force -ErrorAction SilentlyContinue
if (Test-Path $backup) { Move-Item $backup $opt -Force }
Remove-Item Env:WW_QUICKPLAY -ErrorAction SilentlyContinue

# 6) relatório
$left = @(Get-DevJava).Count
Write-Output "Carregou: $ready (em ${loadSecs}s) | Crash: $crashed | Processos que sobraram: $left"
if (Test-Path $log) {
    Select-String -Path $log -Pattern $ModId -SimpleMatch | Where-Object { $_.Line -match 'WARN|ERROR|Exception' } |
        Select-Object -First 25 | ForEach-Object { $_.Line }
    if ($crashed) { Select-String -Path $log -Pattern 'Exception|Caused by' | Select-Object -First 15 | ForEach-Object { $_.Line } }
}
