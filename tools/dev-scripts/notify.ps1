# Aviso no canto da tela ao terminar um pedido. Uso: notify.ps1 "Título" "Mensagem"
# Janela própria (sempre por cima, canto inferior direito, com som): aparece mesmo com "Não perturbe" ligado.
# Some sozinha em 60 s (para com o mouse em cima) ou ao clicar. Também marca o painel do status.ps1 como concluído.
# Botão "Jogar no perfil de testes" quando o project.json tem curseforgeInstance (o usuário clica; o Claude nunca abre o jogo).
# -NoLaunch tira o botão. Roda num processo separado: volta na hora e nunca trava quem chamou.
param([string]$Title = '', [string]$Text = '', [switch]$NoLaunch)
try { . (Join-Path $PSScriptRoot 'project.ps1') } catch { $ModName = 'Mod'; $CfInstance = '' }
if (-not $Text) { $Text = $Title; $Title = $ModName }
if (-not $Title) { $Title = $ModName }

try { . (Join-Path $PSScriptRoot 'hud\hud-load.ps1') } catch { }
if (-not ('WWHud.App' -as [type])) {
    # o hud.cs não compilou: aviso simples para nunca ficar sem aviso
    Start-Process powershell.exe -WindowStyle Hidden -ArgumentList @('-NoProfile', '-Command',
        "Add-Type -AssemblyName System.Windows.Forms; [System.Media.SystemSounds]::Asterisk.Play(); [System.Windows.Forms.MessageBox]::Show('$($Text -replace "'", "''")', '$($Title -replace "'", "''") - pronto!')")
    exit 0
}
if ([WWHud.App]::IsRunning()) { [WWHud.Store]::SetStatus('', $Text, 100, $true) }

$enc = { param($s) [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($s)) }
$launch = ''
if (-not $NoLaunch -and $CfInstance) {
    try {
        $inst = Join-Path $env:USERPROFILE "curseforge\minecraft\Instances\$CfInstance\minecraftinstance.json"
        $json = [IO.File]::ReadAllText($inst, [Text.Encoding]::UTF8) | ConvertFrom-Json
        $guid = $json.guid; $game = if ($json.gameId) { $json.gameId } else { 432 }
        if ($guid) { $launch = "curseforge://launch-game?instanceId=$guid&gameId=$game" }
    } catch { }
}
Start-Process powershell.exe -WindowStyle Hidden -ArgumentList @(
    '-NoProfile', '-STA', '-ExecutionPolicy', 'Bypass', '-File', "`"$(Join-Path $PSScriptRoot 'hud\run-toast.ps1')`"",
    '-Title', (& $enc $Title), '-Text', (& $enc $Text), '-Launch', $(if ($launch) { & $enc $launch } else { '""' }))
