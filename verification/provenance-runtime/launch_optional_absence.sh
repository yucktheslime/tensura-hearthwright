#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
export JAVA_HOME="$ROOT/tools/jdk21"
export PATH="$JAVA_HOME/bin:$PATH"
export GRADLE_USER_HOME="$ROOT/gradle-home"
export JAVA_TOOL_OPTIONS="-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
if [[ -n "${HTTPS_PROXY:-}" ]]; then
    PX="$(python -c 'import os,urllib.parse;print(urllib.parse.urlsplit(os.environ["HTTPS_PROXY"]).hostname)')"
    PP="$(python -c 'import os,urllib.parse;print(urllib.parse.urlsplit(os.environ["HTTPS_PROXY"]).port)')"
    export GRADLE_OPTS="-Dhttp.proxyHost=$PX -Dhttp.proxyPort=$PP -Dhttps.proxyHost=$PX -Dhttps.proxyPort=$PP -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
fi
cd "$ROOT/optional_absence_verification_project"
exec "$ROOT/tools/gradle-8.12.1/bin/gradle" "$@" --no-daemon --console plain
