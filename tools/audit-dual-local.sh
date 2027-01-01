#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd);cd "$ROOT"
PIDS=()
cleanup(){ for pid in "${PIDS[@]}";do kill "$pid" 2>/dev/null || true;done; }
trap cleanup EXIT
J="$ROOT/.tools/jdk-25.0.5.1+2/bin/java"
SERVER_JAR=$(find "$ROOT/.tools/game/server-extracted/META-INF/versions" -name '*.jar' | head -1)
CP="$SERVER_JAR:$(find "$ROOT/.tools/game/server-extracted/META-INF/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
(cd "$ROOT/run-dual/server";exec "$J" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED -Dfabric.gameJarPath="$SERVER_JAR" -cp "$CP" net.fabricmc.loader.impl.launch.knot.KnotServer nogui) >qa/dual-server.log 2>&1 & PIDS+=("$!")
for i in {1..120};do if grep -q 'Done (' qa/dual-server.log;then break;fi;if ! kill -0 "${PIDS[0]}" 2>/dev/null;then tail -30 qa/dual-server.log;exit 1;fi;sleep 1;done
base=$((100+RANDOM%300));d1=$base;d2=$((base+1))
for d in "$d1" "$d2";do Xorg :$d -config "$ROOT/.tools/xserver/xorg.conf" -logfile "$ROOT/qa/dual-xorg$d.log" -noreset -ac -nolisten unix -listen tcp >"qa/dual-xorg$d-console.log" 2>&1 & PIDS+=("$!");done
sleep 2
DISPLAY=127.0.0.1:$d1 timeout 180 ./tools/run-local-client.sh run-dual/sender Sender sender 127.0.0.1:25579 >qa/dual-sender.log 2>&1 & sender=$!;PIDS+=("$sender")
DISPLAY=127.0.0.1:$d2 timeout 180 ./tools/run-local-client.sh run-dual/receiver Receiver receiver 127.0.0.1:25579 >qa/dual-receiver.log 2>&1 & PIDS+=("$!")
wait "$sender" || true
for log in qa/dual-{server,sender,receiver}.log;do echo "---$log";grep -E 'DUAL_|UNMUTE_QA|Unmute failed|Mixin.*failed' "$log" | tail -60 || true;done
