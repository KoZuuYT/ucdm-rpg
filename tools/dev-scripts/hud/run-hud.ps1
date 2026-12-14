# Processo do painel (lançado escondido pelo status.ps1; só um por vez)
. (Join-Path $PSScriptRoot 'hud-load.ps1')
[WWHud.Scene]::ArtDir = Join-Path $PSScriptRoot 'art'
[WWHud.App]::RunHud()
