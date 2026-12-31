#!/usr/bin/env bash
# Run only on the freshly created Actions emulator. Keep traces and device logs on the runner.
set -euo pipefail

adb install app/build/outputs/apk/profile/app-profile.apk
adb install benchmark/build/outputs/apk/profile/benchmark-profile.apk
report="$RUNNER_TEMP/collection.txt"

adb shell am instrument -w -r --no-window-animation \
  -e class com.suna.measure.GenerateProfiles \
  com.suna.measure/androidx.test.runner.AndroidJUnitRunner > "$report"
if ! grep -Fxq 'OK (2 tests)' "$report" ||
   ! grep -Fxq 'INSTRUMENTATION_CODE: -1' "$report"; then
  grep -B 4 -A 8 '^INSTRUMENTATION_STATUS: stack=' "$report" || true
  tail -32 "$report"
  exit 1
fi

# AndroidX may also write timestamped copies, traces and a baseline from the launch journey.
# Only pass the untimestamped startup and listening profiles to the importer.
captures="$RUNNER_TEMP/captures"
mkdir -p "$captures"
adb pull /sdcard/Android/media/com.suna.measure/. "$captures" >/dev/null
mkdir -p "$RUNNER_TEMP/journeys"
find "$captures" -type f \( -name '*launch-startup-prof.txt' -o -name '*listen-baseline-prof.txt' \) \
  -exec cp '{}' "$RUNNER_TEMP/journeys/" \;
find "$captures" -type f -name '*-prof.txt' -printf '%f\n'
python3 tools/import_profiles.py "$RUNNER_TEMP/journeys" | tee -a "$GITHUB_STEP_SUMMARY"

for profile in app/src/main/baselineProfiles/*-prof.txt; do
  profgen validate "$profile"
done
