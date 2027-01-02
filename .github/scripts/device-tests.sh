#!/usr/bin/env bash
set -euo pipefail

if [[ "${GITHUB_ACTIONS:-}" != true || "${ANDROID_SERIAL:-}" != emulator-* ]] ||
  [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 &&
     "$(adb shell getprop ro.boot.qemu | tr -d '\r')" != 1 ]]; then
  echo 'Run only on the disposable Actions emulator.'
  exit 1
fi

on_failure() {
  # Limit diagnostics to exceptions on this disposable image. Keep the full device log private.
  adb logcat -d -b crash -b system -b main -v brief AndroidRuntime:E SystemServer:E \
    Watchdog:E libc:F ActivityManager:E Zygote:E mapper.ranchu:F '*:S' | tail -50 || true
}
trap on_failure ERR

adb logcat -G 16M
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
report="$RUNNER_TEMP/instrumentation.txt"
if [[ "$SUITE" == screenoff ]]; then
  [[ "$API_LEVEL" == 34 ]]
  adb shell am instrument -w -r --no-window-animation -e sunaScreenOff true \
    -e class com.suna.player.ScreenOffTest \
    com.suna.player.test/androidx.test.runner.AndroidJUnitRunner | tee "$report"
  grep -Fxq 'OK (1 test)' "$report"
  grep -Fxq 'INSTRUMENTATION_CODE: -1' "$report"
  adb logcat -d -v raw -s SunaScreen:I | grep '^Screen off ' | tee -a "$GITHUB_STEP_SUMMARY"
  exit 0
fi
options=()
evidence=()
if [[ "$API_LEVEL" == 34 ]]; then
  options+=(-e sunaFixtures true -e sunaNetworkFixture true)
fi
if (( API_LEVEL >= 29 )); then
  # Run before any other test can grant music library access to the app.
  fresh="$RUNNER_TEMP/owned-download.txt"
  fixture=()
  youtube='com.suna.player.DownloadTest#saveSelectedYouTubeRecordingFromTheMenuAndPlayItOffline'
  opus='com.suna.player.DownloadTest#saveOpusFromTheFormatPickerAndPlayItOffline'
  recovery='com.suna.player.DownloadTest#confirmAacAfterDeniedOpusAndPlayItOffline'
  m4a_recovery='com.suna.player.DownloadTest#confirmAacAfterDeniedM4aAndPlayItOffline'
  audius='com.suna.player.DownloadTest#saveFromOnlineResultsThenPlayTheLocalFileWithOnlineMusicOff'
  case "$SUITE" in
    youtube) cases=$youtube; fixture=(-e sunaYouTubeFixture true); expected="OK (1 test)" ;;
    download) cases=$audius; fixture=(-e sunaPublicFixture true); expected="OK (1 test)" ;;
    tests) cases="$opus,$youtube,$recovery,$m4a_recovery,$audius"; expected="OK (5 tests)" ;;
    *) exit 1 ;;
  esac
  adb shell am instrument -w -r --no-window-animation -e sunaFreshInstall true "${fixture[@]}" \
    -e class "$cases" \
    com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$fresh"
  if ! grep -Fxq "$expected" "$fresh" || ! grep -Fxq "INSTRUMENTATION_CODE: -1" "$fresh"; then
    grep -B 5 -A 26 '^INSTRUMENTATION_STATUS: stack=' "$fresh" || true
    tail -20 "$fresh"
    exit 1
  fi
  echo 'Saved and played audio on a fresh install without library access.'
  if [[ "$SUITE" == youtube ]]; then
    adb logcat -d -v raw -s SunaDownload:I | grep -Fx 'Verified YouTube audio and local playback'
    echo 'The Blender Foundation trailer saved to Music/Suna and played with online music off.' >> "$GITHUB_STEP_SUMMARY"
    exit 0
  fi
  if [[ "$SUITE" == download ]]; then
    adb logcat -d -v raw -s SunaDownload:I | grep -Fx 'Verified the CC0 recording and started local playback'
    adb logcat -d -v raw -s SunaDownload:I | grep -Fx 'Streamed and sought through the CC0 fixture'
    echo 'The CC0 fixture streamed, played after a seek, saved via Downloads, matched the pinned WAV and played with online music off.' >> "$GITHUB_STEP_SUMMARY"
    exit 0
  fi
  # Do not carry playback, preferences or services from the isolated test into the suite.
  adb shell am force-stop com.suna.player
  adb shell pm clear com.suna.player | grep -Fx Success
  if (( API_LEVEL == 37 )); then
    # Separate the two instrumentation sessions across system-server lifetimes.
    adb reboot
    timeout 180 adb wait-for-device
    deadline=$((SECONDS + 180))
    until adb shell getprop sys.boot_completed | grep -q 1; do
      (( SECONDS < deadline )) || exit 1
      sleep 2
    done
    adb shell input keyevent KEYCODE_WAKEUP
    adb shell wm dismiss-keyguard
    adb logcat -G 16M
  fi
fi
if [[ "$API_LEVEL" == 29 ]]; then
  # This AOSP image limits apps to a 16 MiB heap. Exercise the 10k library and 2k queue
  # in a fresh process, without retaining Compose instrumentation from earlier cases.
  stress="$RUNNER_TEMP/stress.txt"
  stress_log="$RUNNER_TEMP/stress-log.txt"
  classes='com.suna.player.LargeLibraryTest,com.suna.player.RecoveryTest'
  adb shell am instrument -w -r --no-window-animation -e class "$classes" \
    com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$stress"
  if ! grep -Fxq 'INSTRUMENTATION_CODE: -1' "$stress" || ! grep -Eq '^OK \([0-9]+ tests\)$' "$stress"; then
    grep -B 5 -A 26 '^INSTRUMENTATION_STATUS: stack=' "$stress" || true
    tail -20 "$stress"
    exit 1
  fi
  adb logcat -d -v threadtime -s TestRunner:I SunaQueue:I > "$stress_log"
  adb shell am force-stop com.suna.player
  adb shell pm clear com.suna.player | grep -Fx Success
  options+=(-e notClass "$classes")
  evidence+=(--stress "$stress" "$stress_log")
fi
if ! adb shell am instrument -w -r --no-window-animation \
  "${options[@]}" \
  com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$report"; then
  # A system service can terminate the runner before it prints a JUnit result.
  echo '::error::Android instrumentation terminated early.'
  tail -30 "$report"
  on_failure
  exit 1
fi
if ! python3 tools/device_report.py --instrumentation "$report" "${evidence[@]}" > "$RUNNER_TEMP/results.json"; then
  grep -B 5 -A 26 '^INSTRUMENTATION_STATUS: stack=' "$report" || true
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
  for screen in song-card online-nav online-search online-library discover languages more-songs mood made-for-you daily-online daily-loading autoplay waveform lyrics downloads download-offer download-saved track-menu youtube-offer youtube-saved \
      m4a-offer fast-offer download-progress recover-opus-retry recover-m4a-retry recover-m4a-saved; do
    adb exec-out run-as com.suna.player cat "files/$screen.png" > "$RUNNER_TEMP/fixtures/$screen.png"
    file "$RUNNER_TEMP/fixtures/$screen.png" | grep -F 'PNG image data'
  done

  # Interrupt a synthetic transfer and inspect the queue from a new process.
  # The general suite and screenshots above must be complete before resetting this emulator.
  adb shell am force-stop com.suna.player
  adb shell pm clear com.suna.player | grep -Fx Success
  restart='com.suna.player.DownloadTest#interruptedMusicSaveRestoresPausedWithoutReusingTheDocumentGrant'
  for phase in prepare restore; do
    result="$RUNNER_TEMP/download-$phase.txt"
    adb shell am instrument -w -r --no-window-animation -e sunaRestart "$phase" -e class "$restart" \
      com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$result"
    grep -Fxq 'INSTRUMENTATION_CODE: -1' "$result" && grep -Fxq 'OK (1 test)' "$result" || {
      tail -40 "$result"
      exit 1
    }
    adb shell am force-stop com.suna.player
  done
  adb logcat -d -v raw -s SunaDownload:I | grep -Fx 'Verified notification and cancellation'
  echo 'Pending Music save reopened paused. Picker grant excluded. Opt-out cleared the journal.' | tee -a "$GITHUB_STEP_SUMMARY"
fi
