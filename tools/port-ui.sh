#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd);cd "$ROOT"
V=$1; BASE="$ROOT/.tools/ports/$V"; RUN="$BASE/ui";J="$ROOT/.tools/jdk-25.0.5.1+2/bin"
mkdir -p "$RUN/"{mods,natives,tmp,unmute,classes}
cp -r run-dual/sender/config "$RUN/"
cp run-dual/sender/options.txt "$RUN/options.txt"
sed -i 's/^guiScale:.*/guiScale:2/' "$RUN/options.txt"
ln -sfn "$ROOT/.tools/modelqa/voicepacks" "$RUN/unmute/voicepacks"
for p in "$BASE/mods/"*.jar;do cp "$p" "$RUN/mods/";done
cp "$BASE"/unmute-*.jar "$RUN/mods/"
CP="$BASE/game/client.jar:$(find "$BASE/game/libraries" "$ROOT/.tools/deps/loader" "$BASE/nested" -name '*.jar' | paste -sd: -)"
cp qa/release/ui/src/io/github/adminddm/unmuteqa/UiHarness.java "$RUN/UiHarness.java"
if "$J/javap" -classpath "$BASE/game/client.jar" net.minecraft.client.gui.Gui | grep -q 'Screen screen()';then
 sed -i 's/mc\.screen/mc.gui.screen()/g;s/mc\.setScreen(/mc.gui.setScreen(/g;s/mc\.getMainRenderTarget()/mc.gameRenderer.mainRenderTarget()/g' "$RUN/UiHarness.java"
fi
"$J/javac" --release 25 -proc:none -cp "$CP" -d "$RUN/classes" "$RUN/UiHarness.java"
cp qa/release/ui/resources/fabric.mod.json "$RUN/classes/"
"$J/jar" cf "$RUN/mods/qa-ui.jar" -C "$RUN/classes" .
d=$((100+RANDOM%300))
Xorg :$d -config "$ROOT/.tools/xserver/xorg.conf" -logfile "$RUN/xorg.log" -noreset -ac -nolisten unix -listen tcp > "$RUN/xorg-console.log" 2>&1 & xp=$!
trap 'kill "$xp" 2>/dev/null || true' EXIT
sleep 2
cd "$RUN"
export DISPLAY=127.0.0.1:$d LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
# SDL 3 requires EGL on the dummy Xorg QA display (GLX visual unavailable).
if [[ -d "$BASE/game/libraries/org/lwjgl/lwjgl-sdl" ]];then export SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_EGL_ALLOW_GETDISPLAY_FALLBACK=1 SDL_OPENGL_FORCE_SRGB_FRAMEBUFFER=0;fi
assetindex=$(python -c 'import json,sys;print(json.load(open(sys.argv[1]))["assetIndex"]["id"])' "$BASE/game/manifest.json")
CL="$BASE/game/client.jar:$(find "$BASE/game/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
timeout 120 "$J/java" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -Dunmute.qa.uiCustomOnly="${UI_CUSTOM_ONLY:-false}" -Dunmute.qa.sampleModel="$ROOT/.tools/modelqa/custom/irina.onnx" -Dfabric.gameJarPath="$BASE/game/client.jar" -Dorg.lwjgl.system.SharedLibraryExtractPath="$RUN/natives" -Djava.io.tmpdir="$RUN/tmp" -Dminecraft.launcher.brand=UnmuteQA -Dminecraft.launcher.version=1 -cp "$CL" net.fabricmc.loader.impl.launch.knot.KnotClient --username QA --uuid 77777777-7777-7777-7777-777777777777 --version "$V" --gameDir "$RUN" --assetsDir "$ROOT/.tools/game/assets" --assetIndex "$assetindex" --accessToken 0 --clientId 0 --xuid 0 --versionType release --width 1000 --height 700 >"$RUN/client.log" 2>&1
grep 'UI_' "$RUN/client.log"
! grep -q UI_ERROR "$RUN/client.log"
