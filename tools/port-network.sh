#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd);cd "$ROOT"
V=$1; BASE="$ROOT/.tools/ports/$V"; RUN="$BASE/network"
J="$ROOT/.tools/jdk-25.0.5.1+2/bin/java"
mkdir -p "$RUN" "$BASE/game/server-extracted"
python - "$BASE/game/server.jar" "$BASE/game/server-extracted" <<'PY'
import sys,zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
 for x in z.namelist():
  if x.endswith('.jar') and x.startswith(('META-INF/libraries/','META-INF/versions/')):z.extract(x,sys.argv[2])
PY
for r in server sender receiver;do
 mkdir -p "$RUN/$r/"{mods,natives,tmp}
 cp -r "$ROOT/run-dual/$r/config" "$RUN/$r/"
 for file in server.properties eula.txt options.txt;do if [ -f "$ROOT/run-dual/$r/$file" ];then cp "$ROOT/run-dual/$r/$file" "$RUN/$r/";fi;done
 rm -f "$RUN/$r/mods/"*.jar
 for mod in "$BASE/mods/"*.jar;do case "$mod" in *modmenu*) continue;;esac;ln "$mod" "$RUN/$r/mods/";done
 if [[ -f "$BASE/qa-dual.jar" ]];then cp "$BASE/qa-dual.jar" "$RUN/$r/mods/qa-dual.jar";else cp "$ROOT/build/qa-dual.jar" "$RUN/$r/mods/qa-dual.jar";fi
done
cp "$BASE"/unmute-*.jar "$RUN/sender/mods/"
mkdir -p "$RUN/sender/unmute";ln -sfn "$ROOT/.tools/modelqa/voicepacks" "$RUN/sender/unmute/voicepacks"
export LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null
# SDL 3 requires EGL on the dummy Xorg QA display (GLX visual unavailable).
if [[ -d "$BASE/game/libraries/org/lwjgl/lwjgl-sdl" ]];then export SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_EGL_ALLOW_GETDISPLAY_FALLBACK=1 SDL_OPENGL_FORCE_SRGB_FRAMEBUFFER=0;fi
PIDS=()
cleanup(){ for pid in "${PIDS[@]}";do kill "$pid" 2>/dev/null || true;done; }
trap cleanup EXIT
SERVER_JAR=$(find "$BASE/game/server-extracted/META-INF/versions" -name '*.jar' | head -1)
CP="$SERVER_JAR:$(find "$BASE/game/server-extracted/META-INF/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
(cd "$RUN/server";exec "$J" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED -Dfabric.gameJarPath="$SERVER_JAR" -cp "$CP" net.fabricmc.loader.impl.launch.knot.KnotServer nogui) >"$BASE/dual-server.log" 2>&1 & PIDS+=("$!")
for i in {1..120};do if grep -q 'Done (' "$BASE/dual-server.log";then break;fi;if ! kill -0 "${PIDS[0]}" 2>/dev/null;then tail -30 "$BASE/dual-server.log";exit 1;fi;sleep 1;done
base=$((100+RANDOM%300));d1=$base;d2=$((base+1))
for d in "$d1" "$d2";do Xorg :$d -config "$ROOT/.tools/xserver/xorg.conf" -logfile "$BASE/xorg$d.log" -noreset -ac -nolisten unix -listen tcp >"$BASE/xorg$d-console.log" 2>&1 & PIDS+=("$!");done
sleep 2
CL="$BASE/game/client.jar:$(find "$BASE/game/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
assetindex=$(python -c 'import json,sys;print(json.load(open(sys.argv[1]))["assetIndex"]["id"])' "$BASE/game/manifest.json")
client(){ local role=$1;local n=$2;local display=$3;local dir="$RUN/$role";cd "$dir";DISPLAY=127.0.0.1:$display exec "$J" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -Dfabric.gameJarPath="$BASE/game/client.jar" -Dunmute.qa.role="$role" -Dorg.lwjgl.system.SharedLibraryExtractPath="$dir/natives" -Djava.io.tmpdir="$dir/tmp" -Dminecraft.launcher.brand=UnmuteQA -Dminecraft.launcher.version=1 -cp "$CL" net.fabricmc.loader.impl.launch.knot.KnotClient --username "$n" --uuid "$(python -c 'import uuid,sys;print(uuid.uuid3(uuid.NAMESPACE_DNS,sys.argv[1]))' "$n")" --version "$V" --gameDir "$dir" --assetsDir "$ROOT/.tools/game/assets" --assetIndex "$assetindex" --accessToken 0 --clientId 0 --xuid 0 --versionType release --width 700 --height 400 --quickPlayMultiplayer 127.0.0.1:25579; }
(client sender Sender "$d1") >"$BASE/dual-sender.log" 2>&1 & sender=$!;PIDS+=("$sender")
(client receiver Receiver "$d2") >"$BASE/dual-receiver.log" 2>&1 & PIDS+=("$!")
for i in {1..160};do if ! kill -0 "$sender" 2>/dev/null;then break;fi;sleep 1;done
if kill -0 "$sender" 2>/dev/null;then echo timeout;exit 1;fi
for log in "$BASE"/dual-{server,sender,receiver}.log;do echo "---$log";grep -E 'DUAL_|UNMUTE_QA|Unmute failed|Mixin.*failed' "$log" | tail -60 || true;done
sed 's@r=Path(\x27qa\x27)@r=Path(\x27.\x27)@' "$ROOT/qa/release/assert_dual.py" > "$BASE/assert_dual.py"
(cd "$BASE"; python assert_dual.py)
