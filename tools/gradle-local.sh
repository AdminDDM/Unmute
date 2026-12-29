#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="$PWD/.tools/jdk-25.0.5.1+2" PATH="$PWD/.tools/jdk-25.0.5.1+2/bin:$PATH" GRADLE_USER_HOME="$PWD/.gradle-home"
PROXY=$(python -c 'import os,urllib.parse; u=urllib.parse.urlparse(os.environ.get("HTTPS_PROXY","")); print(f"-Dhttps.proxyHost={u.hostname} -Dhttps.proxyPort={u.port} -Dhttp.proxyHost={u.hostname} -Dhttp.proxyPort={u.port}" if u.hostname else "")')
exec .tools/gradle-9.8.2/bin/gradle $PROXY -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts --no-daemon "$@"
