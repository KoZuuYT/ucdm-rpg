# Compila o mod e copia o .jar para <pasta do mod>\libs (e para o perfil de testes do CurseForge, se configurado).
# Uso: powershell -ExecutionPolicy Bypass -File .\build-and-export.ps1
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'tools\dev-scripts\project.ps1')
Set-Location $ProjRoot
Use-Jdk21

& .\gradlew.bat build --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { throw "Build falhou (código $LASTEXITCODE)" }

$jar = "build\libs\$ModId-$ModVersion.jar"
if (-not (Test-Path $jar)) { throw "Jar não encontrado: $jar" }

New-Item -ItemType Directory -Force $ExportDir | Out-Null
# A pasta libs é o registro das versões: nada é apagado nem substituído. Se a mesma versão for exportada de novo
# com outro conteúdo, ganha um número no fim (ucdmrpg-1.0.0-2.jar).
$name = "$ModId-$ModVersion.jar"
$n = 1
while ((Test-Path (Join-Path $ExportDir $name)) -and
        (Get-FileHash (Join-Path $ExportDir $name)).Hash -ne (Get-FileHash $jar).Hash) {
    $n++
    $name = "$ModId-$ModVersion-$n.jar"
}
Copy-Item $jar (Join-Path $ExportDir $name) -Force
Write-Host "Exportado: $ExportDir\$name"

# Perfil de testes do CurseForge: põe o jar novo e tira os antigos, mesmo com o jogo aberto.
if ($CfInstance) {
    $testMods = Join-Path $env:USERPROFILE "curseforge\minecraft\Instances\$CfInstance\mods"
    if (Test-Path $testMods) {
        Copy-Item $jar $testMods -Force
        Write-Host "Perfil de testes atualizado: $testMods\$ModId-$ModVersion.jar"
        $old = @(Get-ChildItem $testMods -Filter "$ModId-*.jar" | Where-Object Name -ne "$ModId-$ModVersion.jar")
        $locked = @()
        foreach ($file in $old) {
            try { Remove-Item $file.FullName -Force -ErrorAction Stop } catch { $locked += $file.FullName }
        }
        if ($locked) {
            # o jogo aberto segura o jar antigo: um vigia escondido o apaga assim que o jogo fechar
            $list = ($locked | ForEach-Object { "'" + $_.Replace("'", "''") + "'" }) -join ','
            $watch = "`$f = @($list); `$end = (Get-Date).AddHours(24); while ((Get-Date) -lt `$end -and (`$f | Where-Object { Test-Path -LiteralPath `$_ })) { `$f | ForEach-Object { Remove-Item -LiteralPath `$_ -Force -ErrorAction SilentlyContinue }; Start-Sleep -Seconds 2 }"
            $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($watch))
            Start-Process powershell -ArgumentList '-NoProfile', '-WindowStyle', 'Hidden', '-EncodedCommand', $encoded -WindowStyle Hidden
            Write-Host "Jogo aberto: o jar antigo sai sozinho quando ele fechar."
        }
    }
}
