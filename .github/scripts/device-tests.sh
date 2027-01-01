#!/usr/bin/env bash
set -euo pipefail

adb logcat -G 16M
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
report="$RUNNER_TEMP/instrumentation.txt"
options=()
if [[ "$API_LEVEL" == 34 ]]; then
  options+=(-e sunaFixtures true)
fi
if (( API_LEVEL >= 29 )); then
  # Run before any other test can grant music library access to the app.
  fresh="$RUNNER_TEMP/owned-download.txt"
  adb shell am instrument -w -r --no-window-animation -e sunaFreshInstall true \
    -e class 'com.suna.player.DownloadTest#saveFromOnlineResultsThenPlayTheLocalFileWithOnlineMusicOff' \
    com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$fresh"
  if ! grep -Fxq "OK (1 test)" "$fresh" || ! grep -Fxq "INSTRUMENTATION_CODE: -1" "$fresh"; then
    tail -75 "$fresh"
    exit 1
  fi
  echo 'Saved and played an original on a fresh install without library access.'
fi
if ! adb shell am instrument -w -r --no-window-animation \
  "${options[@]}" \
  com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$report"; then
  # A system service can terminate the runner before it prints a JUnit result.
  echo '::error::Android instrumentation terminated early.'
  tail -30 "$report"
  exit 1
fi
if ! python3 tools/device_report.py --instrumentation "$report" > "$RUNNER_TEMP/results.json"; then
  grep -B 5 -A 8 '^INSTRUMENTATION_STATUS: stack=' "$report" || true
  tail -30 "$report"
  exit 1
fi
cat "$RUNNER_TEMP/results.json"
{
  echo "## Android API $API_LEVEL"
  echo '```json'
  cat "$RUNNER_TEMP/results.json"
  echo '```'
} >> "$GITHUB_STEP_SUMMARY"

if [[ "$API_LEVEL" == 34 ]]; then
  # Only the named synthetic screens. Never collect a device recording or filesystem dump.
  mkdir -p "$RUNNER_TEMP/fixtures"
  for screen in online-search download-offer download-saved; do
    adb exec-out run-as com.suna.player cat "files/$screen.png" > "$RUNNER_TEMP/fixtures/$screen.png"
    file "$RUNNER_TEMP/fixtures/$screen.png" | grep -F 'PNG image data'
  done
fi
