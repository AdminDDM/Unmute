#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd);cd "$ROOT"
RUN="$ROOT/.tools/ui-release";mkdir -p "$RUN/"{mods,natives,tmp,unmute}
cp -r run-dual/sender/config "$RUN/"
cp run-dual/sender/options.txt "$RUN/options.txt"
sed -i 's/^guiScale:.*/guiScale:2/' "$RUN/options.txt"
ln -sfn "$ROOT/.tools/modelqa/voicepacks" "$RUN/unmute/voicepacks"
for p in run-dual/sender/mods/*;do case "$p" in *qa-dual*)continue;;esac;cp "$p" "$RUN/mods/";done
cp build/qa-ui.jar "$RUN/mods/"
J="$ROOT/.tools/jdk-25.0.5.1+2/bin/java"
CP="$ROOT/.tools/game/client.jar:$(find "$ROOT/.tools/game/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
d=$((100+RANDOM%300))
Xorg :$d -config "$ROOT/.tools/xserver/xorg.conf" -logfile "$RUN/xorg.log" -noreset -ac -nolisten unix -listen tcp > "$RUN/xorg-console.log" 2>&1 & xp=$!
trap 'kill "$xp" 2>/dev/null || true' EXIT
sleep 2
cd "$RUN"
export DISPLAY=127.0.0.1:$d LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
timeout 120 "$J" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -Dfabric.gameJarPath="$ROOT/.tools/game/client.jar" -Dorg.lwjgl.system.SharedLibraryExtractPath="$RUN/natives" -Djava.io.tmpdir="$RUN/tmp" -Dminecraft.launcher.brand=UnmuteQA -Dminecraft.launcher.version=1 -cp "$CP" net.fabricmc.loader.impl.launch.knot.KnotClient --username QA --uuid 77777777-7777-7777-7777-777777777777 --version 26.1.2 --gameDir "$RUN" --assetsDir "$ROOT/.tools/game/assets" --assetIndex 30 --accessToken 0 --clientId 0 --xuid 0 --versionType release --width 1000 --height 700 >"$RUN/client.log" 2>&1
grep 'UI_' "$RUN/client.log"
