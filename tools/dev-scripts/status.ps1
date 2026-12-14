# Painel "no que o Claude está trabalhando": janelinha sempre por cima (canto superior direito) com a tarefa, o passo
# atual, o tempo e uma barra de progresso. Dá para arrastar, recolher numa pílula (–), silenciar e esconder (×) até a
# próxima tarefa. O nome no topo vem do project.json (modName). Uso:
#   status.ps1 "Refazendo a armadura" -Progress 5 -Eta 25 -Detail "lendo o código"   tarefa nova + estimativa EM MINUTOS
#   status.ps1 -Progress 60 -Detail "rodando os gametests"                           mesma tarefa, novo passo
#   status.ps1 -Detail "gradle build" -IfRunning                                     só atualiza se o painel estiver aberto
#   status.ps1 -Done   conclui      |   status.ps1 -Off   fecha      |   status.ps1 -Unhide   mostra de novo
param([string]$Task = '', [int]$Progress = -2, [string]$Detail = '<keep>', [int]$Eta = 0, [switch]$Done, [switch]$Off, [switch]$Unhide, [switch]$IfRunning)
. (Join-Path $PSScriptRoot 'hud\hud-load.ps1')
if ($Off) { [WWHud.Store]::SetOff(); exit 0 }
if ($Unhide) { [WWHud.Store]::Unhide(); exit 0 }
$running = [WWHud.App]::IsRunning()
if ($IfRunning -and -not $running) { exit 0 }
try {
    . (Join-Path $PSScriptRoot 'project.ps1')
    [IO.Directory]::CreateDirectory([WWHud.Store]::Dir) | Out-Null
    [IO.File]::WriteAllText((Join-Path ([WWHud.Store]::Dir) 'brand.txt'), $ModName, (New-Object Text.UTF8Encoding $false))
} catch { }
[WWHud.Store]::SetStatus($Task, $Detail, $Progress, $Done.IsPresent, $Eta)
if (-not $running -and -not $Done) {
    Start-Process powershell.exe -WindowStyle Hidden -ArgumentList @(
        '-NoProfile', '-STA', '-ExecutionPolicy', 'Bypass', '-File', "`"$(Join-Path $PSScriptRoot 'hud\run-hud.ps1')`"")
}
