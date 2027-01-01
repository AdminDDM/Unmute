#!/bin/bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd);cd "$ROOT"; signal="$ROOT/run/server/ready.signal"; rm -f "$signal"; PIDS=();cleanup(){ for pid in "${PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done; };trap cleanup EXIT
J="$ROOT/.tools/jdk-25.0.5.1+2/bin/java";SERVER_JAR=$(find "$ROOT/.tools/game/server-extracted/META-INF/versions" -name '*.jar' | head -1);CP="$SERVER_JAR:$(find "$ROOT/.tools/game/server-extracted/META-INF/libraries" "$ROOT/.tools/deps/loader" -name '*.jar' | paste -sd: -)"
(cd "$ROOT/run/server"; exec "$J" -Xmx1400m -XX:ActiveProcessorCount=3 --enable-native-access=ALL-UNNAMED -Dfabric.gameJarPath="$SERVER_JAR" -Dunmute.qa.signal="$signal" -cp "$CP" net.fabricmc.loader.impl.launch.knot.KnotServer nogui) >qa/game-server.log 2>&1 & PIDS+=("$!")
for i in {1..120}; do if grep -q 'Done (' qa/game-server.log; then break; fi; if ! kill -0 "${PIDS[0]}" 2>/dev/null; then tail -70 qa/game-server.log;exit 1;fi;sleep 1;done
if ! grep -q 'Done (' qa/game-server.log;then tail -50 qa/game-server.log;exit 1;fi
base=$((100+RANDOM%300)); d1=$base; d2=$((base+1)); d3=$((base+2)); for d in "$d1" "$d2" "$d3"; do Xorg :$d -config "$ROOT/.tools/xserver/xorg.conf" -logfile "$ROOT/qa/xorg$d.log" -noreset -ac -nolisten unix -listen tcp >"qa/xorg$d-console.log" 2>&1 & PIDS+=("$!");done
sleep 2
DISPLAY=127.0.0.1:$d1 timeout 210 ./tools/run-local-client.sh run/sender Sender sender 127.0.0.1:25579 "$signal" >qa/game-sender.log 2>&1 & sender=$!;PIDS+=("$sender")
DISPLAY=127.0.0.1:$d2 timeout 210 ./tools/run-local-client.sh run/receiver Receiver receiver 127.0.0.1:25579 "$signal" >qa/game-receiver.log 2>&1 & PIDS+=("$!")
DISPLAY=127.0.0.1:$d3 timeout 210 ./tools/run-local-client.sh run/outsider Outsider outsider 127.0.0.1:25579 "$signal" >qa/game-outsider.log 2>&1 & PIDS+=("$!")
(sleep 35; for d in "$d1" "$d2" "$d3"; do DISPLAY=127.0.0.1:$d timeout 5 import -window root "$ROOT/qa/audit-display-$d.png" || true; done; sleep 40; for d in "$d1" "$d2" "$d3"; do DISPLAY=127.0.0.1:$d timeout 5 import -window root "$ROOT/qa/audit-display-$d-later.png" || true; done) & PIDS+=("$!")
wait "$sender" || true
for log in qa/game-{server,sender,receiver,outsider}.log; do echo "---$log";grep -E 'UNMUTE_QA|Unmute failed|Mixin.*failed' "$log" || true; done
