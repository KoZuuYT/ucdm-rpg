# Dados do projeto para os outros scripts. Uso: . "$PSScriptRoot\project.ps1"
# Lê tools/dev-scripts/project.json (vale para todos) + project.local.json (só desta máquina, fora do git)
# e o gradle.properties.
#   $ProjRoot   raiz do template (onde fica o gradlew)
#   $ModId      mod_id do gradle.properties      $ModVersion  mod_version
#   $ModName    nome bonito do mod               $ModDir      pasta do mod (do usuário)
#   $ExportDir  <ModDir>\libs                    $CfInstance  nome da instância do CurseForge (pode ser vazio)
#   $CoAuthor   linha "Nome <email>" do Co-Authored-By dos commits
#   Use-Jdk21   prepara JAVA_HOME (JDK 25) e TMP só com ASCII (nome de usuário com acento quebra o Java)
$ProjRoot = (Resolve-Path "$PSScriptRoot\..\..").Path
$cfgPath = Join-Path $PSScriptRoot 'project.json'
$Proj = if (Test-Path $cfgPath) { [IO.File]::ReadAllText($cfgPath, [Text.Encoding]::UTF8) | ConvertFrom-Json } else { New-Object psobject }

$localPath = Join-Path $PSScriptRoot 'project.local.json'
if (Test-Path $localPath) {
    $local = [IO.File]::ReadAllText($localPath, [Text.Encoding]::UTF8) | ConvertFrom-Json
    foreach ($item in $local.PSObject.Properties) { $Proj | Add-Member -NotePropertyName $item.Name -NotePropertyValue $item.Value -Force }
}

$props = Get-Content (Join-Path $ProjRoot 'gradle.properties') -Encoding UTF8
$ModId = (($props | Where-Object { $_ -match '^mod_id=' }) -replace '^mod_id=', '').Trim()
$ModVersion = (($props | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', '').Trim()

$ModName = if ($Proj.modName) { $Proj.modName } else { $ModId }
$ModDir = if ($Proj.modDir) { $Proj.modDir } else { '' }
$ExportDir = if ($Proj.exportDir) { $Proj.exportDir } elseif ($ModDir) { Join-Path $ModDir 'libs' } else { Join-Path $ProjRoot 'export' }
$CfInstance = if ($Proj.curseforgeInstance) { $Proj.curseforgeInstance } else { '' }
$CoAuthor = if ($Proj.coAuthor) { $Proj.coAuthor } else { 'Claude <noreply@anthropic.com>' }
# Só quem tem acento (ou outro caractere fora do ASCII) no caminho do usuário precisa de pastas especiais
$AsciiUser = $env:USERPROFILE -notmatch '[^\x00-\x7F]'
$GradleTmp = if ($Proj.gradleTmp) { $Proj.gradleTmp } elseif ($AsciiUser) { '' } elseif (Test-Path 'D:\') { 'D:\gradle-tmp' } else { 'C:\gradle-tmp' }

function Use-Jdk21 {
    # nome mantido pelos outros scripts; este projeto (Minecraft 26.3) usa o JDK 25
    $gradleHome = if ($GradleTmp) { Join-Path (Split-Path $GradleTmp -Parent) 'gradle-home' } else { Join-Path $env:USERPROFILE '.gradle' }
    $jdk = $null
    if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\release") -and ((Get-Content "$env:JAVA_HOME\release" -Raw) -match 'JAVA_VERSION="25')) { $jdk = $env:JAVA_HOME }
    foreach ($base in "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java", "$env:ProgramFiles\Microsoft", "$env:ProgramFiles\Zulu", "$gradleHome\jdks", "$env:USERPROFILE\.gradle\jdks") {
        if (-not $jdk -and (Test-Path $base)) {
            $jdk = Get-ChildItem $base -Directory | Where-Object { $_.Name -match '(jdk-?|adoptium-|zulu-?)25' -and (Test-Path (Join-Path $_.FullName 'bin\java.exe')) } |
                Select-Object -First 1 -ExpandProperty FullName
        }
    }
    if (-not $jdk) { throw 'JDK 25 não encontrado. Instale com: winget install EclipseAdoptium.Temurin.25.JDK' }
    $env:JAVA_HOME = $jdk
    $env:Path = "$jdk\bin;$env:Path"
    $env:JAVA_TOOL_OPTIONS = '-Dfile.encoding=UTF-8'
    if ($GradleTmp) {
        # Nome de usuário com acento quebra o worker do Gradle: usa pastas só com ASCII
        New-Item -ItemType Directory -Force $GradleTmp | Out-Null
        $env:TMP = $GradleTmp
        $env:TEMP = $GradleTmp
        $env:GRADLE_USER_HOME = $gradleHome
        $env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$GradleTmp -Djava.io.tmpdir=$GradleTmp -Dfile.encoding=UTF-8"
    }
}
