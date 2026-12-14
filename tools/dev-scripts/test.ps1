# Roda os gametests e mostra só o resumo (erros de compilação, testes que falharam, resultado)
$sp = Split-Path $MyInvocation.MyCommand.Path
try { & "$sp\status.ps1" -Detail 'rodando os gametests' -IfRunning } catch { }
$out = & "$sp\gw.ps1" runGameTest | Out-String
$out -split "`n" | Where-Object { $_ -match '\.java:\d+: error|error:|BUILD (SUCCESSFUL|FAILED)|FAILURE' } | Select-Object -First 40
$log = Join-Path (Resolve-Path "$sp\..\..").Path 'build\run\gameTest\logs\latest.log'
if (Test-Path $log) {
    Select-String -Path $log -Pattern 'required tests|failed|Exception in|GameTestAssert' | Select-Object -Last 25 | ForEach-Object { $_.Line }
}
