#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
J=.tools/jdk-25.0.5.1+2/bin
CP=".tools/game/client.jar:.tools/svc.jar:$(find .tools/game/libraries .tools/deps -name '*.jar' | paste -sd: -)"
mkdir -p build/classes build/libs
"$J/javac" --release 25 -proc:none -encoding UTF-8 -cp "$CP" -d build/classes $(find src/main/java -name '*.java')
