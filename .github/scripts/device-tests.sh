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
adb shell am instrument -w -r --no-window-animation \
  "${options[@]}" \
  com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$report"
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
  # Only the named synthetic demo. Never collect a device screenshot, recording or filesystem dump.
  mkdir -p "$RUNNER_TEMP/fixtures"
  adb exec-out run-as com.suna.player cat files/online-search.png > "$RUNNER_TEMP/fixtures/online-search.png"
  file "$RUNNER_TEMP/fixtures/online-search.png" | grep -F 'PNG image data'
fi
