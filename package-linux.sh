#!/usr/bin/env bash
# Builds a self-contained Linux app (Java included) in dist/rpg-engine and a .tar.gz of it.
set -euo pipefail
cd "$(dirname "$0")"

./mvnw -q -T1C package

staging=$(mktemp -d)
trap 'rm -rf "$staging"' EXIT
jpackage --type app-image --name rpg-engine --dest "$staging" \
  --input rpg-mcp/target/app --main-jar rpg-mcp.jar \
  --main-class dev.rpgengine.desktop.DesktopLauncher \
  --add-modules java.base,java.desktop,java.logging,java.sql,jdk.unsupported \
  --jlink-options "--strip-debug --no-header-files --no-man-pages" \
  --java-options "--enable-native-access=ALL-UNNAMED"

mkdir -p dist
rm -rf dist/rpg-engine dist/rpg-engine-linux-x64.tar.gz
mv "$staging/rpg-engine" dist/
tar -czf dist/rpg-engine-linux-x64.tar.gz -C dist rpg-engine
echo "Run it with: dist/rpg-engine/bin/rpg-engine"
