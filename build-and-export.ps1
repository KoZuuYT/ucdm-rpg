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
# Remove versões antigas do mesmo mod na pasta libs antes de copiar a nova.
Get-ChildItem $ExportDir -Filter "$ModId-*.jar" -ErrorAction SilentlyContinue | Where-Object Name -ne "$ModId-$ModVersion.jar" | Remove-Item -Force
Copy-Item $jar $ExportDir -Force
Write-Host "Exportado: $ExportDir\$ModId-$ModVersion.jar"

# Perfil de testes do CurseForge: troca o jar antigo pelo novo.
if ($CfInstance) {
    $testMods = Join-Path $env:USERPROFILE "curseforge\minecraft\Instances\$CfInstance\mods"
    if (Test-Path $testMods) {
        Get-ChildItem $testMods -Filter "$ModId-*.jar" | Where-Object Name -ne "$ModId-$ModVersion.jar" | Remove-Item -Force
        Copy-Item $jar $testMods -Force
        Write-Host "Perfil de testes atualizado: $testMods\$ModId-$ModVersion.jar"
    }
}
