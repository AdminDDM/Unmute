#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd);cd "$ROOT"
V=$1; BASE="$ROOT/.tools/ports/$V"; J="$ROOT/.tools/jdk-25.0.5.1+2/bin/java"
CP="$ROOT/build/qa-all:$BASE/game/client.jar:$(find "$BASE/game/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
EXTRA=(); SUFFIX=;
if [[ "${2:-}" == real ]];then
 SUFFIX=-real
fi
for x in svc pv;do
 if [[ "$SUFFIX" == -real ]];then
  EXTRA=("-Dunmute.qa.realPacks=$ROOT/.tools/modelqa/voicepacks")
  if [[ "$x" == pv ]];then
   # PvCaptureCheck imports custom IDs, so run in a fresh test directory.
   PACK=$(mktemp -d "$BASE/real-models-XXXXXX")
   mkdir -p "$PACK/voicepacks"
   for p in "$ROOT"/.tools/modelqa/voicepacks/*;do case "$p" in */custom|*/custom-rc1) continue;;esac;cp -al "$p" "$PACK/voicepacks/";done
   ln -s "$ROOT/.tools/modelqa/custom" "$PACK/custom"
   EXTRA=("-Dunmute.qa.realPacks=$PACK/voicepacks")
  fi
 fi
 R="$BASE/$x";cd "$R";case "$x" in svc) FIX="$ROOT/build/qa-all/unmute-svc-fixture.jar";MAIN=SvcRouteLaunch;;pv) FIX="$ROOT/build/qa-pv/unmute-fixture.jar";MAIN=PvCaptureLaunch;;esac
 "$J" -Xmx1000m -XX:ActiveProcessorCount=2 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow "${EXTRA[@]}" -Dfabric.gameJarPath="$BASE/game/client.jar" -Dfabric.addMods="$FIX" -cp "$CP" "$MAIN" > "$BASE/functional-$x$SUFFIX.log" 2>&1
 tail -3 "$BASE/functional-$x$SUFFIX.log"
done
