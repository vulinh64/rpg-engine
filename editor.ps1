# Opens the editor on a folder with game data; on the demo's if none is given.
param([string] $Folder = "$PSScriptRoot\rpg-desktop\src\main\resources\demo")
$ErrorActionPreference = 'Stop'

$jar = "$PSScriptRoot\rpg-editor\target\app\rpg-editor.jar"
if (-not (Test-Path $jar)) {
    Push-Location $PSScriptRoot
    try { & .\mvnw.cmd -q -pl rpg-editor -am package } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { throw "The build failed with exit code $LASTEXITCODE" }
}
java -jar $jar $Folder
exit $LASTEXITCODE
