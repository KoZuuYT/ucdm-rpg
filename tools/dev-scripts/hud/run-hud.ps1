# Processo do painel (lançado escondido pelo status.ps1; só um por vez)
. (Join-Path $PSScriptRoot 'hud-load.ps1')
[WWHud.App]::RunHud()
