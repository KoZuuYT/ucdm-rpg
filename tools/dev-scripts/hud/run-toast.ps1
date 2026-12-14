# Processo do aviso de fim (lançado escondido pelo notify.ps1). Título e texto chegam em base64 (acentos a salvo).
param([string]$Title, [string]$Text, [string]$Launch = '')
. (Join-Path $PSScriptRoot 'hud-load.ps1')
[WWHud.Scene]::ArtDir = Join-Path $PSScriptRoot 'art'
$d = { param($s) [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($s)) }
[WWHud.App]::RunToast((& $d $Title), (& $d $Text), $(if ($Launch) { & $d $Launch } else { '' }))
