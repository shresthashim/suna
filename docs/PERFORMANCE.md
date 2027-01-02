# Measuring Suna

## Current checks and scope

### Suna 1.4.0 playback profiles

The [Android 14 collection](https://github.com/shresthashim/suna/actions/runs/53268160992) covered launch and listening. Android SDK `profgen` matched all 1,926 startup rules and 2,632 combined baseline rules to the unminified profile APK. The [profile importer](../tools/import_profiles.py) verifies the complete pair before installation.

The [benchmark workflow](../.github/scripts/benchmark.sh) installs the minified benchmark variant and runs four AndroidX cases on an API 34 emulator. It exports numeric metrics only. Use this for diagnosis. Physical phone launch time, energy use and frame pacing can differ.

```sh
gh workflow run device.yml --ref main -f suite=benchmark -f api=34
gh workflow run device.yml --ref main -f suite=screenoff -f api=34
```

### Android 14 launch and scrolling

The [1.4.0 benchmark](https://github.com/shresthashim/suna/actions/runs/53269567424) ran five iterations of each case on one hosted x86_64 emulator. [Numeric samples](measurements/api34-1.4.0.json) include the individual launch times and frame measurements.

| Launch | Median initial display | Median full display | Full display range |
| --- | ---: | ---: | ---: |
| Cold, no compilation | 614.9 ms | 1,893.1 ms | 1,777.5–1,955.4 ms |
| Cold, profile installed | 675.3 ms | 1,843.3 ms | 1,758.4–1,975.9 ms |
| Warm, profile installed | 246.2 ms | 246.2 ms | 118.5–376.7 ms |

The profiled cold run reached a usable library 49.8 ms sooner at the median. The initial frame took 60.4 ms longer and the full-display ranges overlap. These results do not establish a speedup over 1.3.0. The earlier Android 15 measurements below used a different host and Android image.

Five scrolling runs produced 366 frames. CPU frame duration was 4.7 ms at the median and 17.1 ms at P95. Frame overrun was −10.1 ms at the median and +2.4 ms at P95. Some frames missed their deadlines. Compare changes on the same phone at the same refresh rate.

A [second run](https://github.com/shresthashim/suna/actions/runs/53272450728) repeated all four cases with the final song card layout. The [372 sampled frames](measurements/api34-1.4.0-grid.json) had a median CPU duration of 6.3 ms and a P95 of 20.8 ms. Frame overrun at P95 was +5.6 ms. The median full display times were 1,941.5 ms cold without compilation, 1,950.2 ms cold with the profile and 249.0 ms warm. The order of the two cold medians changed between runs. Use these samples to locate slow frames and repeat the measurement on the same physical hardware before attributing a change to the layout.

### Suna 1.3.0 playback profiles

Adding recommendations changed the Home collection method. Two startup rules in the previous profile no longer matched the APK. The [Android 14 collector](https://github.com/shresthashim/suna/actions/runs/53253256494) repeated launch, playback, queue and search on x86_64. The local profile APK matched all 1,806 startup rules and 2,528 combined baseline rules. The optimized APK also passed a strict profile dump. This checks profile coverage. Launch time needs a separate timed comparison.

### Suna 1.2.2 playback profiles

The [verification build](https://github.com/shresthashim/suna/actions/runs/53160752739) matched all 1,695 startup and 2,348 baseline rules against the profile APK after the download changes. The optimized APK also passed a local strict profile dump. The existing profiles still cover the recorded journeys.

### Suna 1.2.1 playback profiles

The two-part [YouTube Music transfer](TEST_REPORT.md#download-speed-and-audio-quality) added a cache directory provider to the app’s music client. Checking the previous profiles against the new APK found 20 unmatched rules in each file. Startup rules also appear in the baseline, so the counts overlap.

A fresh [Android 14 collection](https://github.com/shresthashim/suna/actions/runs/53152818824) repeated app launch, local playback, the queue and search. All 1,695 startup rules and 2,348 baseline rules matched the unminified APK. [Verify Suna](../.github/workflows/verify.yml) now checks every committed rule against the current APK before building the release. The checks establish that Android can use the profiles. They do not measure launch time.

### Suna 1.2.0 playback profiles

The [Android 14 collector](https://github.com/shresthashim/suna/actions/runs/53134706703) reran the launch and listening journeys on x86_64 after [direct downloads](https://github.com/shresthashim/suna/commit/9b42e07ada9d8989628954afe69f31ab3eed5027) changed the playback client. Android SDK `profgen print` found three stale startup rules in the prior files.

The fresh [startup profile](../app/src/main/baselineProfiles/startup-prof.txt) matched all 1,689 rules in the corresponding unminified profile APK. The [baseline profile](../app/src/main/baselineProfiles/baseline-prof.txt) matched all 2,354 rules including startup. A strict profile dump also succeeded on the [optimized 1.2.0 APK](TEST_REPORT.md#suna-120-on-github). These counts establish coverage. Measuring launch time still requires a timed comparison.

### Suna 1.1.0 playback profiles

The [Android 14 job](https://github.com/shresthashim/suna/actions/runs/53099051460) collected launch and listening profiles on an x86_64 emulator after the [video listener fix](https://github.com/shresthashim/suna/commit/ca180e6105f6f37c8898ec7f4cf1fe6b83eaf28e). We compared both pairs with `profgen print` against the profile APK built from the [1.1.0 release branch](https://github.com/shresthashim/suna/commit/097c1706917fbe6029aed16c63b80daa3dc6ae01), including the final FLAC change. The optimized release APK also passed a strict profile dump.

| Rules | Previous matches | 1.1.0 matches |
| --- | ---: | ---: |
| [Startup](../app/src/main/baselineProfiles/startup-prof.txt) | 1,570 of 1,584 | 1,678 of 1,678 |
| [Combined baseline](../app/src/main/baselineProfiles/baseline-prof.txt) | 2,195 of 2,219 | 2,413 of 2,413 |

The combined profile includes the startup rules. A match confirms a class or method is present. Measuring startup improvement requires timed comparisons on the same device.

### Profile refresh · 1 January 2027

The [Android 14 collector](https://github.com/shresthashim/suna/actions/runs/53014934026) ran the launch and listening journeys on a disposable AOSP x86_64 emulator. The unminified APK used the [same application code](https://github.com/shresthashim/suna/commit/559af1e621cd8e507b28c392f6876240b0c64ff0) as the [54-case device checks](TEST_REPORT.md#read-only-playback-and-library-state).

| Rules | Previous file matched in this APK | Refreshed file matched in this APK |
| --- | ---: | ---: |
| Startup | 989 of 1,155 | 1,584 of 1,584 |
| Combined baseline | 1,281 of 1,622 | 2,219 of 2,219 |

Android SDK `profgen print` checked the exact class and method descriptors against the capture APK. The baseline includes startup rules, so the two counts overlap. These counts show which rules apply to this build. Startup speed and battery impact still need measurements on physical hardware.

The release, preview and minified benchmark builds share the committed rules. The capture build excludes previous Suna rules, so a new collection starts independently. Libraries can contribute their own profiles.

### Suna 1.0.0 measurements

Both Suna 1.0.0 debug runs used Android 14 on x86_64 with the emulator capped at 4,224 MiB. Each cell shows one observation. These timings depend on the host and tell us little about streaming startup or physical devices.

| Build | Return to Watch | 2,000-entry queue | Rebuffers | Underruns |
| --- | ---: | ---: | ---: | ---: |
| [Initial features](measurements/connected/api34-1.0.json) | 688 ms | 1,250 ms | 0 | 0 |
| [Final regression run](measurements/connected/api34-1.0-final.json) | 541 ms | 930 ms | 0 | 0 |

The [Android 12 run for 0.2.0](measurements/connected/api31-0.2.json) measured a 605 ms return to Watch and 858 ms to start within a 2,000-entry queue. The [Android 14 run](measurements/connected/api34-0.2.json) used the same APK pair and recorded 510 ms and 1,203 ms respectively. Both displays were 576 × 1216 at 240 dpi. These numbers describe synthetic local media in an emulator. Online startup and seeking also depend on the service, network and encoding. [Functional online checks](TEST_REPORT.md#optional-online-music-on-android-12) cover playback and offline recovery. Physical battery, mobile data and Bluetooth tests are still open.

Keep Gradle and the emulator separate on memory-constrained hosts. The [direct APK workflow](COMPATIBILITY.md#run-the-apks-directly) builds first and runs the device afterward. The following profiles and larger library measurements retain their original dates and workloads.

## Reproduce a profile

Local APK checks require Android SDK Command-line Tools 20.0. The [hosted workflow](../.github/workflows/device.yml) installs this version and checks for `profgen print` before building. If your local tools lack that command, use the following setup on Linux or macOS.

```sh
sdkmanager "cmdline-tools;20.0"
export PATH="$ANDROID_HOME/cmdline-tools/20.0/bin:$PATH"
```

### Collect profiles on GitHub

Run [Android device tests](https://github.com/shresthashim/suna/actions/workflows/device.yml) on a reviewed branch. Choose **profiles** and API **34**. This runs the two [AndroidX journeys](../benchmark/src/main/java/com/suna/measure/GenerateProfiles.kt) on a fresh AOSP emulator with a separate benchmark installation. The full device test suite is a separate selection.

```sh
gh workflow run device.yml --ref main -f suite=profiles -f api=34
```

The [collector](../.github/scripts/collect-profiles.sh) checks the test runner, then passes the launch and listening output to [the importer](../tools/import_profiles.py). The importer validates both files using the Android SDK’s `profgen` and matches every Suna rule to the unminified APK that produced it. Only the two merged text files are retained in the `suna-profiles` artifact for seven days. The job cannot push changes to the branch.

To review a capture, use the run ID shown in Actions and check out the matching source revision. The following commands download into a temporary directory and compare without changing the checkout.

```sh
capture=$(mktemp -d)
gh run download "$RUN_ID" --name suna-profiles --dir "$capture"
./gradlew :app:assembleProfile
python3 tools/import_profiles.py --check "$capture" --apk app/build/outputs/apk/profile/app-profile.apk
git diff --no-index app/src/main/baselineProfiles "$capture"
```

The diff command returns 1 when the text files differ. The profile check returns an error for missing or duplicate rules, non-Suna entries, missing startup flags or descriptors absent from the APK. Omit `"$capture"` to check the committed pair. Without `--apk`, the check only validates the two text files.

Review both files together. After accepting a capture, replace the two files under `app/src/main/baselineProfiles/`, run `./gradlew verifyRelease` and check the measured build. See [Android’s Baseline Profile guide](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile) for the distinction between capturing journeys and measuring performance on a physical device.

### Collect locally

Use a dedicated Android 13 or later test device. The `:benchmark` module installs `com.suna.player.benchmark` and `com.suna.measure`. The target has a separate application ID, uses the SDK's local debug signing configuration and is non-debuggable. It is profileable from the shell. Neither setting changes the normal release manifest.

```sh
./gradlew :benchmark:connectedProfileAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.suna.measure.GenerateProfiles
python3 tools/import_profiles.py --apk app/build/outputs/apk/profile/app-profile.apk
./gradlew :benchmark:connectedBenchmarkAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.suna.measure.MeasureSuna
```

1. The startup journey launches Suna and checks access to Home, with up to 30 iterations.
2. The listening journey selects a local recording, pauses it, opens the queue, uses system Back, scrolls the library and searches. It allows up to 40 iterations.

The importer merges ART flags by descriptor and writes Suna’s two profiles into `app/src/main/baselineProfiles`. R8 rewrites them for the minified target. Regenerate them after changing the main journeys. Timed benchmarks continue to use five measured iterations.

The fixture inserts 48 silent twelve-second WAVs, grants read access to audio for the benchmark install and removes the URIs it created at teardown. Use a clean test library to keep results comparable. A host interruption can prevent teardown. Check the owner package and identifier before removing any residual test items.

## What the numbers mean

- `StartupTimingMetric` measures time to initial and fully drawn frames. `ReportDrawnWhen` waits for settings and a usable snapshot of the local database or the welcome screen. Background reconciliation can still discover new media after that point.
- `CompilationMode.Partial()` requires the packaged profile. The cold control uses `CompilationMode.None()`. Warm launch keeps the process and recreates the activity. Each test records five measured iterations.
- `FrameTimingMetric` measures repeated up and down library swipes. Check both CPU frame duration and how far frames miss their deadlines. Averages can hide slow outliers.
- `LargeLibraryTest` writes 10,000 synthetic rows into in-memory Room, reads and filters them, searches with and without a typo, shuffles, saves the queue and reconciles 2,101 removals. `CollectionScaleTest` is a separate JVM test using 50,000 records before exclusions. Neither measures disk throughput for scanning 50,000 media files.

Find generated logs and Perfetto traces under `benchmark/build/outputs/connected_android_test_additional_output`. Only share traces from synthetic libraries. Inspect versioned APK profiles and packaged permission boundaries with [the build verifier](../tools/verify_artifacts.py).

To prepare numbers for review, pass the AndroidX JSON file to [benchmark_report.py](../tools/benchmark_report.py). It requires all four measurements, checks each iteration and frame count, and writes a new file with numeric samples only. Record the device, build variant and test conditions alongside each report.

```sh
python3 tools/benchmark_report.py path/to/com.suna.measure-benchmarkData.json sample.json
```

## Initial capture · 28 December 2026

Android 15 AOSP x86_64 ran both journeys. Launch stabilized at the fifteenth iteration. The playback recording reached the 15-iteration cap with two matching final iterations, short of the three consecutive matches for strict convergence. The AndroidX collector emitted a valid profile. Initial attempts caught a tap during a fling, a tap on moving controls and a host emulator shutdown. The finished run waited for the actual row, checked play and pause state, used Back and completed all iterations. The temporary fixture count returned to zero.

The importer produced 1,155 startup rules and 1,622 combined rules for Suna classes. The release inventory and dependency-contributed profiles are separate. The two journeys can also be run individually with `#launch` and `#listen` instrumentation method filters. If using AndroidJUnitRunner directly, copy the two untimestamped `*-prof.txt` outputs from `/sdcard/Android/media/com.suna.measure/` into a directory and pass that directory to `tools/import_profiles.py`.

## Library workload before search changes

One debug run on Android 15 x86_64 loaded 10,000 synthetic records in memory. One JVM run measured 50,000 candidate records, including 1,000 excluded by folder. Times are milliseconds. The inputs and runtimes differ so compare subsequent runs within the same row.

| Workload | Build library | First search | Repeated search | Typo |
| --- | ---: | ---: | ---: | ---: |
| Android · 10,000 | 102 | 511 | 11 | 259 |
| Desktop JVM · 50,000 | 214 | 396 | 22 | 146 |

On Android, writing the 10,000 Room records took 362 ms, reading them took 100 ms, smart shuffle took 40 ms, saving the 10,000-entry queue took 61 ms and bulk removal took 8 ms. The JVM also ran a Nepali query in 24 ms and a two-term search in 40 ms. These observations motivated removing per-word temporary strings and preserving normalized search text across unrelated updates.

## Minified emulator measurement · 28 December 2026

The [raw timing samples](measurements/api35-initial.json) retain AndroidX metrics and iteration counts without host paths or traces. AndroidJUnitRunner completed all four Macrobenchmark cases on the Android 15 AOSP x86_64 emulator, 900 × 1950, 360 dpi, SwiftShader, default animation scales and a synthetic library. The fixture granted audio only, with 48 WAVs and nine existing songs. The app variant was minified and non-debuggable. R8 metadata marked the first DEX for startup. The first attempt had merged baseline rules but no startup rules, which required moving both files under `src/main/baselineProfiles`.

| Start mode | First frame, median | Fully drawn, median | Fully drawn, min–max |
| --- | ---: | ---: | ---: |
| Cold without compilation | 292.6 ms | 1,406.4 ms | 1,330.4–1,468.4 ms |
| Cold with profile | 258.9 ms | 1,329.6 ms | 1,276.8–1,366.0 ms |
| Warm with profile | 88.0 ms | 88.0 ms | 71.8–95.7 ms |

The five pairs of library swipes recorded 387 frames. CPU frame duration measured 6.5 ms at the median, 9.5 ms at P95 and 11.1 ms at P99. P99 frame overrun was −3.2 ms. Negative overrun means the frame finished before its deadline. This sample cannot establish sustained frame rates, battery impact or real device performance.

In the median profiled cold-start trace, Perfetto showed four main-thread `postAndWait` calls totaling 878.8 ms during the first 1.35 seconds of the process. Twelve render-thread `shader_compile` slices took 736.0 ms during the same interval. These durations overlap. Cold-start testing clears shader caches. Retest on a real GPU before attributing this delay to the library or changing the artwork.

The development run used `-e androidx.benchmark.suppressErrors EMULATOR` on the instrumentation command line to permit diagnostic measurement on a virtual device. AndroidX marked these results with an emulator warning. The project does not set that option by default. Run on an unplugged, cool, representative phone without the override before making performance claims. Also test a lower-memory device with real large covers, high-resolution files and a full mixed collection.

## Runtime pass

The follow-up removed regex and per-word string splitting from the search loop, reused unchanged search entries after a library update and made queries cancellable. The same inputs produced these measurements in the first passing run after the change.

| Workload | Build library | First search | Repeated search | Typo |
| --- | ---: | ---: | ---: | ---: |
| Android · 10,000 | 92 ms | 241 ms | 11 ms | 50 ms |
| Desktop JVM · 50,000 | 113 ms | 279 ms | 10 ms | 23 ms |

One Android test opened a queue with 2,000 entries in 323 ms from request to playing state. It used the same real media URI with different titles, jumped into the queue at entry 1,501, moved it to the front and removed 999 other items. It verified the current recording and the resulting 1,001 persisted rows. This isolates timeline and persistence costs. It does not measure thousands of codec or file opens.

Timing tests for the service cover a suspended clock when paused, a single wait until a pending sleep deadline, slower background checkpoints and short intervals only near a loop or fade. These checks describe scheduling behavior. Measure power usage on hardware for a battery estimate.

## Return to Watch

The Android 15 [navigation test](../app/src/androidTest/java/com/suna/player/NavigationTest.kt) seeks into a short local MP4, plays past 4.43 seconds in Listen, then taps Watch. It checks the display and compares the media clock with elapsed time from before the click to after the display check. These are individual runs under emulator load.

| Configuration | First frame | Media clock advance | Elapsed | Rebuffers |
| --- | ---: | ---: | ---: | ---: |
| Initial | 517 ms | 738 ms | 1,225 ms | 1 |
| Retain sync sample when possible | 723 ms | 1,222 ms | 1,445 ms | 0 |
| Repeat | 772 ms | 1,268 ms | 1,269 ms | 0 |
| With thumbnail and underrun check | 556 ms | 1,157 ms | 1,157 ms | 0 |

The last run also logged zero audio underruns. The change aims to preserve audio during the switch. First-frame latency still varies with decoder performance and keyframe placement. See [buffer policy](ARCHITECTURE.md#returning-to-watch).
