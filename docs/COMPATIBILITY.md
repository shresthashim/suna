# Android playback checks

These checks used Android emulators. The playback and benchmark tables use test builds with synthetic media. The separate Audius check used a public CC0 recording. The update checks used the signed GitHub APK.

## Suna 1.4.0

[All 111 cases](TEST_REPORT.md#mixes-playback-and-downloads-on-android) passed on Android 8.0, 9, 10, 14 and 17. Results include version-specific checks. The card test compares the artist name with a reference line on each emulator. The file picker works across this range. Saving into Music and restoring pending Music downloads require Android 10 or later.

Android 14 also covered Wi-Fi changes, notification cancellation, recovery of the private queue after process restart and [screen-off playback](TEST_REPORT.md#screen-off-playback-on-android-14). A separate [live test](TEST_REPORT.md#live-catalog-and-cc0-checks) saved a CC0 original, disabled online music and played the file without library access. The hosted YouTube test stopped at sign-in. The [Linux file checks](TEST_REPORT.md#live-catalog-and-cc0-checks) saved the trailer as M4A and AAC.

All five [signed upgrades](TEST_REPORT.md#signed-updates-from-130) retained the Android UID, playlist, completed onboarding and offline default. Autoplay settings survived an app restart. Android 14 and 17 also checked language selection, Wi-Fi only and online opt-out in airplane mode.

## Suna 1.3.0

[All 94 cases](TEST_REPORT.md#discovery-autoplay-and-transfers-on-android) passed on Android 8.0, 9, 10, 14 and 17. Checks covered local recommendations and the large-text language picker, local and HLS autoplay, sleep and queue edits, Fast Download persistence and recovery, and speed and remaining time.

The live Audius transfer and offline playback passed on Android 14. The live YouTube request on that emulator needed sign-in. [Separate Kotlin client checks](TEST_REPORT.md#live-music-and-file-checks) on Ubuntu covered all 20 language searches, related songs from both services and byte-identical M4A downloads in both modes.

The [signed upgrade checks](TEST_REPORT.md#signed-updates-from-122) installed 1.3.0 over 1.2.2 on all five Android versions. Each kept the existing playlist, onboarding state, Android UID and offline setting. Autoplay stayed enabled after a restart and could be turned off again. Android 14 and 17 also retained three selected Discover languages across restarts.

## Suna 1.2.2

[All 86 cases](TEST_REPORT.md#download-recovery-on-android) passed on Android 8.0, 9, 10, 14 and 17. Each emulator saved and played AAC after simulated Opus and M4A refusals. Android 10 and later also repeated the save on a fresh install without library permission. On Android 10, a separate process on the same emulator ran the library and recovery classes within the 16 MiB heap.

The live Android 14 Audius check passed. The YouTube Music check stopped at sign-in. [Live transfer results](TEST_REPORT.md#live-file-requests-and-aac) document separate checks using the Kotlin client on Linux.

The [signed upgrade checks](TEST_REPORT.md#signed-updates-from-121) installed 1.2.2 over the public 1.2.1 APK on all five versions. Each retained the app UID, the existing playlist, completed onboarding and the offline setting.

## Suna 1.2.1

[Five Android runs](TEST_REPORT.md#parallel-downloads-on-android) each passed 79 tests on Android 8.0, 9, 10, 14 and 17. The fixtures covered two-part transfers, a change of source between requests, a single restart, verified Opus packets, storage errors and offline playback. [Live timings](TEST_REPORT.md#download-speed-and-audio-quality) came from the Kotlin client on Linux.

The [signed update checks](TEST_REPORT.md#signed-updates-from-120) verified the move from 1.2.0 to 1.2.1 on all five versions. The previous playlist, onboarding state and online opt-in choice survived.

## Suna 1.2.0

[Five emulator runs](TEST_REPORT.md#saving-youtube-music-audio) covered Android 8.0, 9, 10, 14 and 17. Each passed all 75 tests, including the song menu, Opus, M4A, segmented AAC and playback of the local file after disabling online music. Android 10, 14 and 17 also saved and played synthetic Opus, M4A and WAV files without access to the rest of the library.

The [signed upgrade checks](TEST_REPORT.md#signed-updates-from-110) installed 1.2.0 over 1.1.0 on all five versions. Android preserved the app UID. Suna reopened an existing playlist and kept online music off.

## Suna 1.1.0

[Android 8.0, 9, 10, 14 and 17](TEST_REPORT.md#android-playback-and-upgrades) each passed 64 tests and a signed upgrade from Suna 1.0.0. The test table links each APK update, playback run and JSON report. The [Android 14 transfer](TEST_REPORT.md#public-audius-transfer-on-android-14) also checked the original WAV on disk against the source and started playback with online music disabled.

On Android 8 and 9, use **Choose location** for device downloads. On Android 10 and later, **Save to Music** creates the file under `Music/Suna`. The [guide](ONLINE.md#save-a-file-for-offline-listening) explains which files Suna can find in the library.

## Development builds after 1.0.0

[Android 8.0 and 14](TEST_REPORT.md#read-only-playback-and-library-state) each passed 54 cases after the Kotlin core and state changes. These results use the development APK. The installation and signing evidence below covers the published 1.0.0 release.

## GitHub updates on Android 8.0, 9 and 14

The [1.0.0 release checks](TEST_REPORT.md#suna-100-on-github) installed the GitHub APK over both preview versions. All three devices kept their playlists, favorites and paused queues. Android 8.0 used the original signing certificate. Android 9 and 14 accepted the successor.

## Suna 1.0.0 on Android 14

The [final debug suite](measurements/connected/api34-1.0-final.json) passed 53 of 53 tests on API 34, x86_64, 4 KiB pages. Audio played for 13 of 16 local samples. Returning to Watch took 541 ms without a rebuffer or underrun. The 2,000-entry queue test took 930 ms. Compare the [earlier feature run](measurements/connected/api34-1.0.json) and [live catalog checks](TEST_REPORT.md#two-online-catalogs-on-android-14).

## Suna 0.2.0 on Android 12 and 14

The [31 December run](measurements/connected/api31-0.2.json) used API 31, 4 KB pages and a fresh x86_64 AOSP image. All **45 tests** passed. Thirteen of the sixteen local codec samples played. Watch returned in 605 ms with zero rebuffers and audio underruns. The 2,000-entry queue check took 858 ms. See [discovery and replay](TEST_REPORT.md#discovery-and-day-replay) and the separate [live service checks](TEST_REPORT.md#optional-online-music-on-android-12). The live checks depend on connectivity, region and service availability.

The [Android 14 run](measurements/connected/api34-0.2.json) used the same APK pair on a fresh API 34 image. All **45 tests** passed and the same 13 samples played. Watch returned in 510 ms with zero rebuffers and audio underruns. The 2,000-entry queue check took 1,203 ms. See the [separate GitHub APK check](TEST_REPORT.md#android-14-verification) for a clean install, streaming without storage access and widget controls.

## Earlier local playback matrix

The table below preserves the earlier 34-test runs. The new streaming, calendar and widget changes still need field testing on the other versions.

| Android · results | API | Pages | Tests passed | Samples played | Watch | 2,000 entries |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [8.0.0](measurements/connected/api26.json) | 26 | 4 KB | 34 | 11/16 | 256 ms | 702 ms |
| [8.1.0](measurements/connected/api27.json) | 27 | 4 KB | 34 | 13/16 | 235 ms | 687 ms |
| [9](measurements/connected/api28.json) | 28 | 4 KB | 34 | 13/16 | 324 ms | 756 ms |
| [10](measurements/connected/api29.json) | 29 | 4 KB | 34 | 13/16 | 221 ms | 549 ms |
| [11](measurements/connected/api30.json) | 30 | 4 KB | 34 | 13/16 | 608 ms | 586 ms |
| [12](measurements/connected/api31.json) | 31 | 4 KB | 34 | 13/16 | 504 ms | 632 ms |
| [12L](measurements/connected/api32.json) | 32 | 4 KB | 34 | 13/16 | 611 ms | 460 ms |
| [13](measurements/connected/api33.json) | 33 | 4 KB | 34 | 13/16 | 618 ms | 289 ms |
| [14](measurements/connected/api34.json) | 34 | 4 KB | 34 | 13/16 | 614 ms | 1,499 ms |
| [16](measurements/connected/api36.json) | 36 | 4 KB | 34 | 13/16 | 580 ms | 402 ms |
| [17](measurements/connected/api37-16kb.json) | 37.0 | 16 KB | 34 | 13/16 | 891 ms | 633 ms |
| [17](measurements/connected/api37.json) | 37.2 | 4 KB | 34 | 13/16 | 791 ms | 570 ms |

The [decoder recovery build](TEST_REPORT.md#decoder-recovery-regression-runs) passed 34 tests on each of Android 8.0, 8.1, 9, 10 and the two Android 17 images. Android 11 through 14 and Android 16 show earlier completed runs. Android 15 has [separate playback and performance checks](TEST_REPORT.md).

## What the measurements mean

- **Pages** shows the app's page size. The Android 17 Google APIs x86_64 image [simulates 16 KB userspace](https://source.android.com/docs/core/architecture/16kb-page-size/16kb). Its kernel reported 4 KB. A 16 KB ARM device is still needed for hardware validation.
- **Tests passed** includes checks for unavailable decoders. A missing decoder must produce a playback error and allow recovery to the next valid recording. No test in these runs was skipped.
- **Samples played** counts the [16 synthetic files](../tools/make_codec_samples.py) that produced output. [CodecTest](../app/src/androidTest/java/com/suna/player/CodecTest.kt) checks audio position advancement and selected tracks. Video has its own first-frame callback.
- **Watch** measures the interval from just before tapping Watch in Listen mode to the first rendered frame. The [navigation test](../app/src/androidTest/java/com/suna/player/NavigationTest.kt) also inspects the displayed picture. The clock advanced with zero audio underruns and zero rebuffers during each measured transition.
- **2,000 entries** measures [starting playback at index 1,500](../app/src/androidTest/java/com/suna/player/RecoveryTest.kt) in a queue backed by one MP4. The test moves the current entry, removes 999 others and checks the saved queue size and current index.
- Each JSON file includes the number of frames mixed in a [one-second crossfade](../app/src/androidTest/java/com/suna/player/TransitionTest.kt) and the time to reach the third, different-rate song. WAV and MP3 use separate queues.

These are single observations on shared host hardware. Timing varies with host load. Use the [performance guide](PERFORMANCE.md) for repeated, minified startup and scrolling measurements. A silent virtual audio route cannot establish listening quality, Bluetooth behavior, output resolution or battery life.

## Decode results

Each row groups files that produced the same result. These observations apply to the [sample encodings](../tools/make_codec_samples.py) and images listed above. Two files with the same extension can need different decoders.

| Test files | Android 8.0 | Android 8.1 and 9 | Android 10 and later |
| --- | --- | --- | --- |
| MP3, PCM WAV, AAC in M4A and ADTS, Ogg Vorbis and Opus | Audio | Audio | Audio |
| 16-bit FLAC | No output | Audio | Audio |
| 24-bit FLAC at 96 kHz | No output | Audio via PCM16 | Audio, bypassed PCM16 |
| H.264 with AAC in MP4, MKV and MOV | Sound and picture | Sound and picture | Sound and picture |
| VP9 with Opus in WebM and MPEG-4 Visual with MP3 in AVI | Sound and picture | Sound and picture | Sound and picture |
| ALAC in M4A, WMA v2, MPEG-2 program stream with MP2 | No output | No output | No output |

The Android 8.0 image had no FLAC decoder. On 8.1 and 9 both FLAC files used Suna's integer effects stage. Bypassing that stage on newer images cannot establish the final bit depth at the speakers. [Earlier tests](TEST_REPORT.md#android-8-playback-and-legacy-storage) also caught a crash when the older MP3 decoder switched output formats.

On the Android 17 image with 16 KB userspace, the first H.264 and VP9 decoders failed after initialization. [The recovery run](TEST_REPORT.md#recovering-a-video-decoder-on-android-17) used alternate Android decoders. All tests ran in airplane mode on that image.

## Returning storage

Eject and reconnect were also exercised with a virtual SD card. [Android 8.1](TEST_REPORT.md#reconnecting-a-card-on-android-81) changed the track ID. [Android 10](TEST_REPORT.md#android-10-card-check) kept the ID. Both versions restored the favorite and first playlist slot after screen-off removal. [Android 15](TEST_REPORT.md#removable-storage) covered a folder grant, overlapping access and removing a drive containing the next song.

## Repeat a run

Use the [Android setup instructions](../README.md#build-and-install), Python 3 and a single disposable Android device. An instrumentation run installs and removes the app. Start without an existing Suna installation and keep personal data off the device.

```sh
./gradlew :app:connectedDebugAndroidTest
python3 tools/device_report.py
```

Run the [report tool](../tools/device_report.py) immediately, before disconnecting or running another test. It compares Gradle's XML with every case in the last runner log and checks for a complete set of playback samples. Only version, page size, counts and measurements for the known fixtures leave the tool. If the log has rotated, repeat the run. Keep raw logs local.

### Run the APKs directly

On a memory-constrained host, keep the system image and virtual device on disk. A RAM-backed directory such as `/dev/shm` competes with the emulator for memory. Finish downloading and extracting one image, then build both APKs before starting that emulator. Shut it down before preparing another image. The following commands use the same AndroidJUnitRunner tests. Use a disposable emulator with no previous Suna installation. Run each step on the same device.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
# Start the emulator, then check its identity and wait for Android to finish booting.
adb devices
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
report=$(mktemp)
adb shell am instrument -w -r --no-window-animation \
  com.suna.player.test/androidx.test.runner.AndroidJUnitRunner > "$report"
python3 tools/device_report.py --instrumentation "$report"
```

The terminal status alone can be the same for a passing and failing run. The report tool requires a successful start and finish pair for every expected method, a matching test count and the complete device log. Inspect any failure in the temporary file. Keep the raw output private. After checking the results, remove the two test installations from the disposable emulator before another clean run.

## Run on a hosted emulator

The [Android device tests workflow](../.github/workflows/device.yml) runs on demand. Open [Actions → Android device tests](https://github.com/shresthashim/suna/actions/workflows/device.yml), select **Run workflow**, then choose a reviewed branch, the **tests** suite and API 26, 28, 29, 34 or 37. The [profiles suite](PERFORMANCE.md#collect-profiles-on-github) is for AndroidX profile collection on API 34. From a terminal with GitHub CLI, use the following command.

```sh
gh workflow run device.yml --ref main -f suite=tests -f api=34
```

The hosted Linux runner builds the debug and test APKs, starts a fresh x86_64 emulator, and checks the requested API before installation. It uses the same direct test runner and [result checks](../tools/device_report.py) as the local procedure above. The job summary shows the validated test count, system version, memory page size and playback measurements. Failures include limited diagnostic output. API 34 also saves screenshots made with synthetic test data for two days. Its isolated Wi-Fi test toggles the disposable emulator’s radio and restores the previous preference. Two separate instrumentations then stop the app with a synthetic Music save, reopen that entry paused and confirm opt-out clears the journal. The queued file-picker destination must be absent on the second launch.

Two additional API 34 suites run on demand. **screenoff** locks the emulator for 20 minutes during local playback and checks continued progress. **benchmark** records minified cold and warm starts and frame times. Neither suite measures phone battery life.

```sh
gh workflow run device.yml --ref main -f suite=screenoff -f api=34
gh workflow run device.yml --ref main -f suite=benchmark -f api=34
```

API 28 uses the Google APIs image. The other levels use AOSP. For API 37 the job pins Android SDK Command-line Tools 22.0 and checks `target=android-37.0` before boot. A [previous image setup](https://github.com/shresthashim/suna/actions/runs/53112793171) aborted in the Android graphics mapper. The [target check and rerun](https://github.com/shresthashim/suna/actions/runs/53114589090) passed. A [related emulator report](https://github.com/ReactiveCircus/android-emulator-runner/issues/482) describes the same assertion.

For a [public file transfer](../tools/README.md#verify-a-public-download) or a [signed APK update](../tools/README.md#verify-a-signed-update), choose the corresponding suite explicitly.

A passing run covers the selected virtual device. Check Bluetooth, removable storage, interruptions and battery use on physical hardware separately.
