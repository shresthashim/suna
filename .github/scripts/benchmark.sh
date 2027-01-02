#!/usr/bin/env bash
# Keep traces, filesystem paths and the AndroidX device report on the disposable runner.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "$ANDROID_SERIAL" == emulator-* && "$API_LEVEL" == 34 ]]
adb install app/build/outputs/apk/benchmark/app-benchmark.apk
adb install benchmark/build/outputs/apk/benchmark/benchmark-benchmark.apk
report="$RUNNER_TEMP/measurements.txt"
adb shell am instrument -w -r \
  -e class com.suna.measure.MeasureSuna \
  -e androidx.benchmark.suppressErrors EMULATOR \
  com.suna.measure/androidx.test.runner.AndroidJUnitRunner > "$report"
if ! grep -Fxq 'OK (4 tests)' "$report" || ! grep -Fxq 'INSTRUMENTATION_CODE: -1' "$report"; then
  grep -B 2 -A 12 '^INSTRUMENTATION_STATUS: stack=' "$report" || true
  tail -24 "$report"
  exit 1
fi
# Pull just the four numeric cases. Reject partial iterations and missing frame samples.
adb pull /sdcard/Android/media/com.suna.measure/com.suna.measure-benchmarkData.json "$RUNNER_TEMP/input.json"
python3 tools/benchmark_report.py "$RUNNER_TEMP/input.json" "$RUNNER_TEMP/timings.json" | tee -a "$GITHUB_STEP_SUMMARY"
