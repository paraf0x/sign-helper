#!/bin/sh
# Client gametest on the offline dev client (username Tester), in the hk-gametest docker image under xvfb.
# usage: scripts/gametest.sh <panel|insert|paste|emoji|hanging|record> [bsw]
# "bsw" adds Big Sign Writer from libs-dev/ (scripts/fetch-bsw.sh) and suffixes the PNG names with -bsw.
# Screenshots land in build/gametest/. SIGNHELPER_ONLINE=1 drops --offline (first run, empty Gradle cache).
set -eu
MOD="$(cd "$(dirname "$0")/.." && pwd)"
cd "$MOD"
[ $# -ge 1 ] || { echo "usage: scripts/gametest.sh <panel|insert|paste|emoji|hanging|record> [bsw]" >&2; exit 2; }
SCENARIO="$1"
BSW=
if [ "${2:-}" = bsw ]; then
  BSW=-Pbsw
  [ -f libs-dev/bigsignwriter-3.1.1+26.3.jar ] || { echo "run scripts/fetch-bsw.sh first" >&2; exit 2; }
elif [ -n "${2:-}" ]; then
  echo "second argument must be bsw" >&2; exit 2
fi
OFFLINE=--offline
[ "${SIGNHELPER_ONLINE:-}" = 1 ] && OFFLINE=
rm -rf build/run/clientGameTest/gametest build/run/clientGameTest/screenshots
mkdir -p build/gametest
flock /tmp/claude-1000/heavy.lock docker run --rm -m 3g --user "$(id -u):$(id -g)" -v "$MOD":/w -v /tmp/claude-1000/gh:/gh \
  -e GRADLE_USER_HOME=/gh -e HOME=/tmp -e LIBGL_ALWAYS_SOFTWARE=1 -e DISPLAY=:99 -w /w \
  --entrypoint sh hk-gametest:latest -c "Xvfb :99 -screen 0 1280x1024x24 -nolisten tcp & sleep 3; \
  ./gradlew runClientGameTest -Pscenario=$SCENARIO $BSW --console=plain $OFFLINE"
