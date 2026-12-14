# Carrega o WWHud (hud.cs), compilando só quando o código muda. A dll fica em %LOCALAPPDATA%\WildWonderHud.
if (-not ('WWHud.App' -as [type])) {
    $src = @((Join-Path $PSScriptRoot 'hud.cs'), (Join-Path $PSScriptRoot 'scene.cs'))
    $dir = Join-Path $env:LOCALAPPDATA 'WildWonderHud'
    New-Item -ItemType Directory -Force $dir | Out-Null
    $dll = Join-Path $dir ("wwhud-{0}.dll" -f ($src | ForEach-Object { (Get-Item $_).LastWriteTimeUtc.Ticks } | Measure-Object -Maximum).Maximum)
    if (-not (Test-Path $dll)) {
        # versões antigas (as que estão em uso pelo painel aberto ficam para a próxima)
        Get-ChildItem $dir -Filter 'wwhud-*.dll' | ForEach-Object { Remove-Item $_.FullName -ErrorAction SilentlyContinue }
        Add-Type -Path $src -ReferencedAssemblies System.Windows.Forms, System.Drawing -OutputAssembly $dll -OutputType Library
    }
    if (-not ('WWHud.App' -as [type])) { Add-Type -Path $dll }
}
