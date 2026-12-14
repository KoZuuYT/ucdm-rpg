# Roda tarefas do gradle com o mesmo ambiente do build-and-export.ps1. Uso: gw.ps1 runGameTest | compileJava | ...
param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Tasks)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'project.ps1')
Set-Location $ProjRoot
Use-Jdk21
$ErrorActionPreference = 'Continue'
cmd /c ".\gradlew.bat $($Tasks -join ' ') --no-daemon --console=plain 2>&1"
exit $LASTEXITCODE
