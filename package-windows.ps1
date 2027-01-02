# Builds a self-contained app for 64-bit Windows (Java included) in dist\rpg-engine-windows and a
# .zip of it. Runs on Windows with a JDK 25; on Linux, package-windows.sh makes the same.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# Programs report failure by their exit code, which PowerShell ignores on its own.
function Assert-Success([string] $what) {
    if ($LASTEXITCODE -ne 0) { throw "$what failed with exit code $LASTEXITCODE" }
}

$jpackage = 'jpackage'
if ($env:JAVA_HOME) { $jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage' }
if (-not (Get-Command $jpackage -ErrorAction SilentlyContinue)) {
    throw "Can't find $jpackage. Install a JDK 25 and set JAVA_HOME to its folder."
}

& .\mvnw.cmd -q -T1C package
Assert-Success 'The build'

# Inside dist, because folders can't be moved to another drive.
$staging = 'dist\.staging'
$app = 'dist\rpg-engine-windows'
$zip = 'dist\rpg-engine-windows-x64.zip'
if (Test-Path $staging) { Remove-Item $staging -Recurse -Force }
New-Item $staging -ItemType Directory -Force | Out-Null
try {
    & $jpackage --type app-image --name rpg-engine --dest $staging `
        --input rpg-mcp\target\app --main-jar rpg-mcp.jar `
        --main-class dev.rpgengine.desktop.DesktopLauncher `
        --add-modules 'java.base,java.desktop,java.logging,java.sql,jdk.unsupported' `
        --jlink-options '--strip-debug --no-header-files --no-man-pages' `
        --java-options '--enable-native-access=ALL-UNNAMED'
    Assert-Success 'jpackage'

    foreach ($old in $app, $zip) {
        if (Test-Path $old) { Remove-Item $old -Recurse -Force }
    }
    Compress-Archive -Path "$staging\rpg-engine" -DestinationPath $zip
    Move-Item "$staging\rpg-engine" $app
}
finally {
    Remove-Item $staging -Recurse -Force
}
Write-Host "Run it with: $app\rpg-engine.exe"
