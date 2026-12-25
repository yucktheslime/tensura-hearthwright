#!/usr/bin/env bash
# Run only inside an isolated Xvfb display. One launch, no login, no input injection.
set -euo pipefail
: "${JAVA_HOME:?Set Java 21 JAVA_HOME}"
: "${DISPLAY:?Run under xvfb-run}"
: "${CANDIDATE:?Absolute verified candidate jar path}"
: "${PROBE_DEPENDENCIES:?Absolute pinned mod dependency directory}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
REPORT="$ROOT/client-smoke-report"
PROJECT="$ROOT/verification/client-smoke"
RUN_DIR="$PROJECT/client-run"
mkdir -p "$REPORT" "$RUN_DIR"
rm -f "$REPORT"/{client.log,title.png,diagnostic.png,windows.txt,status.txt}
export LIBGL_ALWAYS_SOFTWARE=1
glxinfo -B > "$REPORT/glxinfo.txt" 2>&1 || true
sha256sum "$CANDIDATE" > "$REPORT/candidate-sha256.txt"
# Keep stdout and stderr, including Gradle/asset-download failures. Separate group for cleanup.
setsid timeout --foreground --signal=TERM --kill-after=20s 600s \
  bash "$ROOT/gradlew" -p "$PROJECT" runClient \
  "-PhearthwrightProbeJar=$CANDIDATE" "-PprobeDependencies=$PROBE_DEPENDENCIES" \
  "-PprobeRunDir=$RUN_DIR" --no-daemon --console=plain >"$REPORT/client.log" 2>&1 &
launch=$!
cleanup(){
  kill -TERM -- "-$launch" 2>/dev/null || true
  sleep 2
  kill -KILL -- "-$launch" 2>/dev/null || true
  wait "$launch" 2>/dev/null || true
  for f in "$RUN_DIR/logs/latest.log" "$RUN_DIR/logs/debug.log"; do
    if [[ -f "$f" ]]; then cp "$f" "$REPORT/"; fi
  done
  if [[ -d "$RUN_DIR/crash-reports" ]]; then
    mkdir -p "$REPORT/crash-reports"
    cp "$RUN_DIR"/crash-reports/*.txt "$REPORT/crash-reports/" 2>/dev/null || true
  fi
}
trap cleanup EXIT
marker='[HEARTHWRIGHT_CLIENT_SMOKE] TITLE_SCREEN_RENDERED'
# Deadline includes official Gradle runtime/artifact preparation as well as launch.
for ((i=0;i<120;i++)); do
  if grep -Fq "$marker" "$REPORT/client.log"; then
    sleep 3
    xwininfo -root -tree > "$REPORT/windows.txt" 2>&1 || true
    if kill -0 "$launch" 2>/dev/null && import -window root "$REPORT/title.png" && \
         identify "$REPORT/title.png" >"$REPORT/image-info.txt" 2>&1; then
      # Guard accidental blank screenshot (solid backgrounds), while the render-event
      # marker independently establishes actual title-screen drawing.
      colors="$(identify -format '%k' "$REPORT/title.png")"
      if [[ "$colors" =~ ^[0-9]+$ ]] && ((colors>=50)); then
        printf 'Title screen rendered; actual Xvfb window screenshot captured.\n' >"$REPORT/status.txt"
        exit 0
      fi
    fi
    printf 'Title-screen render marker found, but screenshot capture or nonblank validation failed.\n' >"$REPORT/status.txt"
    exit 1
  fi
  if ! kill -0 "$launch" 2>/dev/null; then
    printf 'Gradle/client exited before title-screen rendering. See client.log.\n' >"$REPORT/status.txt"
    break
  fi
  sleep 5
done
if [[ ! -f "$REPORT/status.txt" ]]; then
  printf 'Official runtime or graphical launch exceeded the 600-second deadline.\n' >"$REPORT/status.txt"
fi
xwininfo -root -tree > "$REPORT/windows.txt" 2>&1 || true
import -window root "$REPORT/diagnostic.png" 2>/dev/null || true
tail -n 80 "$REPORT/client.log"
exit 1
