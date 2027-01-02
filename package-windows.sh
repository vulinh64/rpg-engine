#!/usr/bin/env bash
# Builds a self-contained app for 64-bit Windows (Java included) in dist/rpg-engine-windows and a
# .zip of it. Runs on Linux: it downloads the Windows parts of the same Java release once.
set -euo pipefail
cd "$(dirname "$0")"

release=25.0.5.1+2
checksum=27262773630249d4173336a35dd8c10636f18a167a648b1dede6380c07d0f39e
archive=OpenJDK25U-jmods_x64_windows_hotspot_${release/+/_}.zip
url=https://github.com/adoptium/temurin25-binaries/releases/download/jdk-${release/+/%2B}/$archive
modules=java.base,java.desktop,java.logging,java.sql,jdk.unsupported

# jlink can only build a runtime of its own release.
installed=$(sed -n 's/^JAVA_RUNTIME_VERSION="\(.*\)"/\1/p' "$JAVA_HOME/release")
case $installed in
  "$release"*) ;;
  *)
    echo "JAVA_HOME has Java $installed, but this script is for $release." >&2
    echo "Use that Java, or change release and checksum here." >&2
    exit 1
    ;;
esac

cache=dist/.windows-java
mkdir -p "$cache"
if ! echo "$checksum  $cache/$archive" | sha256sum --check --status 2>/dev/null; then
  echo "Downloading $archive"
  curl --fail --location --silent --show-error --output "$cache/$archive" "$url"
  echo "$checksum  $cache/$archive" | sha256sum --check --quiet
fi

./mvnw -q -T1C package

staging=$(mktemp -d)
trap 'rm -rf "$staging"' EXIT
unzip -q "$cache/$archive" -d "$staging/java"
jmods=$(dirname "$(find "$staging/java" -name java.base.jmod)")

app=$staging/rpg-engine
mkdir -p "$app/app"
"$JAVA_HOME/bin/jlink" --module-path "$jmods" --add-modules "$modules" \
  --strip-java-debug-attributes --no-header-files --no-man-pages --output "$app/runtime"
cp rpg-mcp/target/app/rpg-mcp.jar "$app/app/"

# What jpackage does on Windows: its own launcher, which reads app/<name of the exe>.cfg.
"$JAVA_HOME/bin/jmod" extract --dir "$staging/jpackage" "$jmods/jdk.jpackage.jmod"
cp "$staging/jpackage/classes/jdk/jpackage/internal/resources/jpackageapplauncherw.exe" \
  "$app/rpg-engine.exe"
printf '%s\r\n' \
  '[Application]' \
  'app.classpath=$APPDIR\rpg-mcp.jar' \
  'app.mainclass=dev.rpgengine.desktop.DesktopLauncher' \
  '' \
  '[JavaOptions]' \
  'java-options=-Djpackage.app-version=1.0' \
  'java-options=--enable-native-access=ALL-UNNAMED' \
  > "$app/app/rpg-engine.cfg"
chmod -R u+w "$app"

rm -rf dist/rpg-engine-windows dist/rpg-engine-windows-x64.zip
(cd "$staging" && zip -qr rpg-engine-windows-x64.zip rpg-engine)
mv "$staging/rpg-engine-windows-x64.zip" dist/
mv "$app" dist/rpg-engine-windows
echo "Unpack dist/rpg-engine-windows-x64.zip on Windows and start rpg-engine.exe"
