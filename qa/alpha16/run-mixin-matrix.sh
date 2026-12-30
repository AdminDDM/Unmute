#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"
J="$PWD/.tools/jdk-25.0.5.1+2/bin"
LOADER=$(find "$PWD/.tools/deps" -name 'fabric-loader-*.jar' -o -name 'asm*.jar' -o -name 'sponge-mixin*.jar' | paste -sd: -)
"$J/javac" --release 25 -proc:none -cp "$LOADER" -d build/qa-pv qa/alpha16/PvMixinLoadCheck.java
CP="$PWD/build/qa-pv:$PWD/.tools/game/client.jar:$(find "$PWD/.tools/game/libraries" -name '*.jar' | paste -sd: -):$LOADER"
mkdir -p .tools/pv-matrix
export ROOT J CP
function runtest(){
 local jar="$1" name; name=$(basename "$jar" .jar)
 local dir="$ROOT/.tools/pv-matrix/$name";mkdir -p "$dir/mods"
 cp "$ROOT/build/libs/unmute-0.1.0-alpha.16-mc26.1.2.jar" "$dir/mods/"
 cp "$ROOT/.tools/deps/fabric-api.jar" "$dir/mods/"
 cp "$jar" "$dir/mods/"
 (cd "$dir"; "$J/java" -Xmx512m --enable-native-access=ALL-UNNAMED -Dfabric.gameJarPath="$ROOT/.tools/game/client.jar" -cp "$CP" PvMixinLoadCheck --gameDir "$dir" --version 26.1.2 --accessToken 0 --username QA --versionType release > output.log 2>&1) || { echo "FAIL $name"; tail -8 "$dir/output.log"; return 0; }
 grep -q 'PV_MIXIN_PASS' "$dir/output.log" && echo "PASS $name" || echo "FAIL $name"
}
export -f runtest
printf '%s\n' "$(realpath "$1")"/*.jar | xargs -P 3 -I{} bash -c 'runtest "$@"' _ {}
