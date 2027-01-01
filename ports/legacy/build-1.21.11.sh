#!/usr/bin/env bash
# Offline build from official Mojang/Fabric input JARs and pinned dependency versions.
# See ports/legacy/README.md. Never ships game or dependency class files.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
P=$(realpath "${1:-$ROOT/.tools/legacy/1.21.11}")
J="${JAVA_HOME:-$ROOT/.tools/jdk-25.0.5.1+2}/bin"
mkdir -p "$P/build-source"
cp -a "$ROOT/src" "$P/build-source/"
(cd "$P/build-source"; patch -p1 < "$ROOT/ports/legacy/1.21.11.patch")
python "$ROOT/ports/legacy/legacy-mappings.py" "$P"
python "$ROOT/ports/legacy/named-intermediary.py" "$P"
mapfile -t libs < <(find "$P/game/libraries" -name '*.jar')
"$J/java" -Xmx2g -XX:ActiveProcessorCount=4 -jar "$P/tiny-remapper.jar" "$P/game/client.jar" "$P/game/client-named.jar" "$P/legacy.tiny" official named "${libs[@]}"
"$J/java" -Xmx2g -XX:ActiveProcessorCount=4 -jar "$P/tiny-remapper.jar" "$P/game/client.jar" "$P/game/client-intermediary.jar" "$P/legacy.tiny" official intermediary "${libs[@]}"
python - "$P" <<'PY'
import pathlib,zipfile,io,sys
p=pathlib.Path(sys.argv[1]);seen=set()
def ingest(z,out):
 for n in z.namelist():
  if n.endswith('.jar'):
   try:
    with zipfile.ZipFile(io.BytesIO(z.read(n))) as inner:ingest(inner,out)
   except zipfile.BadZipFile:pass
  elif n.endswith('.class') and n not in seen and not n.endswith('module-info.class'):
   out.writestr(n,z.read(n));seen.add(n)
with zipfile.ZipFile(p/'mods-aggregate-intermediary.jar','w',zipfile.ZIP_DEFLATED) as out:
 for f in (p/'mods').glob('*.jar'):
  with zipfile.ZipFile(f) as z:ingest(z,out)
PY
"$J/java" -Xmx2g -XX:ActiveProcessorCount=4 -jar "$P/tiny-remapper.jar" "$P/mods-aggregate-intermediary.jar" "$P/mods-aggregate-named.jar" "$P/legacy.tiny" intermediary named "$P/game/client-intermediary.jar" "${libs[@]}"
CP="$P/game/client-named.jar:$P/mods-aggregate-named.jar:$ROOT/.tools/modelqa/voicepacks/runtime/onnxruntime-1.27.0.jar:$ROOT/.tools/deps/loader/*:$(IFS=:;echo "${libs[*]}")"
mkdir -p "$P/build-classes"
"$J/javac" --release 21 -proc:none -encoding UTF-8 -cp "$CP" -d "$P/build-classes" $(find "$P/build-source/src/main/java" -name '*.java')
"$J/jar" cf "$P/compile-unmute.jar" -C "$P/build-classes" . -C "$P/build-source/src/main/resources" .
out="$P/unmute-0.1.0-rc.2-mc1.21.11.jar"
"$J/java" -Xmx1g -XX:ActiveProcessorCount=4 -jar "$P/tiny-remapper.jar" "$P/compile-unmute.jar" "$out" "$P/named-intermediary.tiny" named intermediary "$P/game/client-named.jar" "$P/mods-aggregate-named.jar" "${libs[@]}"
sha256sum "$out"
