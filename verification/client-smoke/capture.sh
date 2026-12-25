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
rm -f "$REPORT"/{client.log,title.png,diagnostic.png,windows.txt,status.txt,live-window.png,live-timestamp.txt,rendered-screen.png,screen-evidence.txt,screen-marker.txt,live-temp.png}
export LIBGL_ALWAYS_SOFTWARE=1
# LWJGL 3.3.3 ships OpenAL Soft with a null driver: real in-memory device,
# no nonexistent ALSA card, no audio output or microphone access.
export ALSOFT_DRIVERS=null
glxinfo -B > "$REPORT/glxinfo.txt" 2>&1 || true
sha256sum "$CANDIDATE" > "$REPORT/candidate-sha256.txt"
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
# Capture while the game process and named X window are both alive. A diagnostic
# is not proof of TitleScreen: the only title label is the strict native marker.
window_capture(){
  local output="$1" id colors
  kill -0 "$launch" 2>/dev/null || return 1
  timeout 5s xwininfo -root -tree > "$REPORT/windows.txt" 2>&1 || return 1
  id="$(awk '/Minecraft/ && $1 ~ /^0x[0-9a-fA-F]+$/ {print $1; exit}' "$REPORT/windows.txt")"
  [[ -n "$id" ]] || return 1
  rm -f "$REPORT/live-temp.png"
  timeout 8s import -window "$id" "$REPORT/live-temp.png" 2>/dev/null || return 1
  colors="$(timeout 5s identify -format '%k' "$REPORT/live-temp.png" 2>/dev/null)" || return 1
  if ! [[ "$colors" =~ ^[0-9]+$ ]] || (( colors<50 )); then
    # Some Mesa/Xvfb combinations do not expose the GL child drawable, but the
    # live desktop can still display the named visible window.
    timeout 8s import -window root "$REPORT/live-temp.png" 2>/dev/null || return 1
    colors="$(timeout 5s identify -format '%k' "$REPORT/live-temp.png" 2>/dev/null)" || return 1
  fi
  [[ "$colors" =~ ^[0-9]+$ ]] && ((colors>=50)) || return 1
  kill -0 "$launch" 2>/dev/null || return 1
  mv "$REPORT/live-temp.png" "$output"
  date -u +'%FT%TZ' > "$REPORT/live-timestamp.txt"
}
marker='[HEARTHWRIGHT_CLIENT_SMOKE] TITLE_SCREEN_RENDERED'
screen_marker='[HEARTHWRIGHT_CLIENT_SMOKE] SCREEN_RENDERED class='
tick_marker='[HEARTHWRIGHT_CLIENT_SMOKE] CLIENT_TICK '
current_state(){ grep -F "$tick_marker" "$REPORT/client.log" | tail -1 || true; }
start=$SECONDS
last_live=-20
last_screen=''
# Leave at least 30 seconds for live diagnostic capture BEFORE timeout.
while (( SECONDS-start < 560 )); do
  if ! kill -0 "$launch" 2>/dev/null; then
    printf 'Gradle/client exited before title-screen rendering. See client.log.\n' >"$REPORT/status.txt"
    break
  fi
  if grep -Fq "$marker" "$REPORT/client.log"; then
    # Do not capture a later changed screen under a stale title marker. Check the
    # current native tick state both before and after the X capture.
    title_state="$(current_state)"
    if [[ "$title_state" == *'screen=net.minecraft.client.gui.screens.TitleScreen overlay=none'* ]] && \
       window_capture "$REPORT/title.png"; then
      if [[ "$(current_state)" == "$title_state" ]]; then
        identify "$REPORT/title.png" >"$REPORT/image-info.txt"
        printf 'Title screen rendered; actual live Xvfb Minecraft window captured.\n' >"$REPORT/status.txt"
        exit 0
      fi
      rm -f "$REPORT/title.png"
    fi
    # Don't label a blank or changed image as title; keep trying while window lives.
  fi
  # Independent real screen class marker, e.g. AccessibilityOnboardingScreen.
  # This is never called “title.png” and never by itself returns success.
  screen="$(grep -F "$screen_marker" "$REPORT/client.log" | tail -1 || true)"
  if [[ -n "$screen" && "$screen" != "$last_screen" ]]; then
    class="${screen#*class=}"
    class="${class%% *}"
    state="$(current_state)"
    if [[ "$state" == *"screen=$class overlay=none"* ]] && window_capture "$REPORT/rendered-screen.png"; then
      if [[ "$(current_state)" == "$state" ]]; then
        printf '%s\n' "$screen" > "$REPORT/screen-marker.txt"
        printf 'Real rendered screen capture; exact native class above. Not verified as Minecraft title.\n' > "$REPORT/screen-evidence.txt"
        last_screen="$screen"
      else
        rm -f "$REPORT/rendered-screen.png" "$REPORT/screen-marker.txt" "$REPORT/screen-evidence.txt"
      fi
    fi
  fi
  elapsed=$((SECONDS-start))
  if (( elapsed-last_live >= 15 )); then
    last_live=$elapsed
    # Keep the newest nonblank screenshot of a living Minecraft window.
    window_capture "$REPORT/live-window.png" || true
  fi
  sleep 3
done
if [[ ! -f "$REPORT/status.txt" ]]; then
  if grep -Fq "$marker" "$REPORT/client.log"; then
    printf 'Title render marker found but no nonblank title screenshot captured before deadline.\n' >"$REPORT/status.txt"
  elif [[ -s "$REPORT/rendered-screen.png" ]]; then
    printf 'A real alternate game screen was rendered; title screen not confirmed.\n' >"$REPORT/status.txt"
  elif [[ -s "$REPORT/live-window.png" ]]; then
    printf 'A live Minecraft window was captured; title-screen render not confirmed.\n' >"$REPORT/status.txt"
  else
    printf 'No title marker or nonblank live window before graphical launch deadline.\n' >"$REPORT/status.txt"
  fi
fi
# Final live snapshot before termination, but preserve earlier nonblank evidence.
if kill -0 "$launch" 2>/dev/null; then
  window_capture "$REPORT/diagnostic.png" || true
fi
rm -f "$REPORT/live-temp.png"
tail -n 80 "$REPORT/client.log"
exit 1
