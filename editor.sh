#!/usr/bin/env bash
# Opens the editor on a folder with game data; on the demo's if none is given.
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
jar="$root/rpg-editor/target/app/rpg-editor.jar"
[ -f "$jar" ] || (cd "$root" && ./mvnw -q -pl rpg-editor -am package)
exec java -jar "$jar" "${1:-$root/rpg-desktop/src/main/resources/demo}"
