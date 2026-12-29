#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
DIR=$(realpath "$1"); NAME=$2; ROLE=$3; SERVER=${4:-}; SIGNAL=${5:-signal.txt}
J="$ROOT/.tools/jdk-25.0.5.1+2/bin/java"
CP="$ROOT/.tools/game/client.jar:$(find "$ROOT/.tools/game/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
ARGS=(); if [[ "$SERVER" == single:* ]]; then ARGS+=(--quickPlaySingleplayer "${SERVER#single:}"); elif [[ -n "$SERVER" ]]; then ARGS+=(--quickPlayMultiplayer "$SERVER"); fi
export LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
cd "$DIR"
exec "$J" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -Dfabric.gameJarPath="$ROOT/.tools/game/client.jar" -Dunmute.qa.role="$ROLE" -Dunmute.qa.signal="$SIGNAL" -Dorg.lwjgl.system.SharedLibraryExtractPath="$DIR/natives" -Djava.io.tmpdir="$DIR/tmp" -Dorg.lwjgl.util.Debug=false -Dminecraft.launcher.brand=UnmuteQA -Dminecraft.launcher.version=1 -cp "$CP" net.fabricmc.loader.impl.launch.knot.KnotClient --username "$NAME" --uuid "$(python -c 'import uuid,sys; print(uuid.uuid3(uuid.NAMESPACE_DNS,sys.argv[1]))' "$NAME")" --version 26.1.2 --gameDir "$DIR" --assetsDir "$ROOT/.tools/game/assets" --assetIndex 30 --accessToken 0 --clientId 0 --xuid 0 --versionType release --width 700 --height 400 "${ARGS[@]}"
