#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"; J="$ROOT/.tools/jdk-25.0.5.1+2/bin"
LOADER=$(find "$ROOT/.tools/deps" -name 'fabric-loader-*.jar' -o -name 'asm*.jar' -o -name 'sponge-mixin*.jar' | paste -sd: -)
CP="$ROOT/build/qa-pv:$ROOT/.tools/game/client.jar:$(find "$ROOT/.tools/game/libraries" -name '*.jar' | paste -sd: -):$LOADER"
mkdir -p .tools/pv-functional-matrix
export ROOT J CP
function runtest(){
 local jar="$1" name; name=$(basename "$jar" .jar)
 case "$name" in *2.1.11|*2.1.12) echo "SKIP $name: upstream game metadata excludes MC 26.1.2";return 0;; esac
 local dir="$ROOT/.tools/pv-functional-matrix/$name";mkdir -p "$dir/mods"
 cp "$ROOT/build/qa-pv/unmute-fixture.jar" "$dir/mods/unmute.jar"
 cp "$ROOT/.tools/deps/fabric-api.jar" "$dir/mods/"
 cp "$jar" "$dir/mods/"
 (cd "$dir"; "$J/java" --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -Xmx512m -Dfabric.gameJarPath="$ROOT/.tools/game/client.jar" -cp "$CP" PvCaptureLaunch --gameDir "$dir" --version 26.1.2 --accessToken 0 --username QA --versionType release > output.log 2>&1) || { echo "FAIL $name"; tail -8 "$dir/output.log"; return 0; }
 grep -q 'PV_CAPTURE_PASS' "$dir/output.log" && echo "PASS $name $(grep PV_CAPTURE_PASS "$dir/output.log")" || echo "FAIL $name"
}
export -f runtest
printf '%s\n' "$(realpath "$1")"/*.jar | xargs -P 3 -I{} bash -c 'runtest "$@"' _ {}
