# Build + export do jar + commit + push. Uso: release.ps1 "Nome do Mod X.Y.Z - resumo"
# O Co-Authored-By vem do project.json (coAuthor). Nunca entram no commit: .claude/ e o que estiver no .gitignore.
param([string]$Title)
. (Join-Path $PSScriptRoot 'project.ps1')
try { & "$PSScriptRoot\status.ps1" -Detail 'compilando, exportando o jar e enviando o commit' -IfRunning } catch { }
$ErrorActionPreference = 'Continue'
Set-Location $ProjRoot
$out = powershell -NoProfile -ExecutionPolicy Bypass -File .\build-and-export.ps1 2>&1 | Out-String
if ($out -notmatch 'Exportado: (.+\.jar)') { Write-Output $out; Write-Output 'EXPORT FALHOU'; exit 1 }
Write-Output "Exportado: $($Matches[1])"
if ($out -match "Perfil de testes atualizado: (.+.jar)") { Write-Output "Perfil de testes: $($Matches[1])" }
$env:Path = "C:\Program Files\Git\cmd;C:\Program Files\GitHub CLI;$env:Path"
$msg = Join-Path $env:TEMP 'mod-commit.txt'
[IO.File]::WriteAllText($msg, "$Title`n`nCo-Authored-By: $CoAuthor`n", (New-Object Text.UTF8Encoding $false))
git add -A
git reset -q -- .claude 2>$null
git commit -q -F $msg
Remove-Item $msg
git push -q 2>&1 | Out-String
git log --oneline -1
