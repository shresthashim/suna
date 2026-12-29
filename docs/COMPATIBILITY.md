# Android playback checks

These runs use Android emulators, a synthetic media library and Suna’s debug APK. Each Android version links to its individual measurements.

| Android · results | API | Pages | Tests passed | Samples played | Watch | 2,000 entries |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [8.0.0](measurements/connected/api26.json) | 26 | 4 KB | 34 | 11/16 | 173 ms | 515 ms |
| [8.1.0](measurements/connected/api27.json) | 27 | 4 KB | 34 | 13/16 | 197 ms | 1,549 ms |

## What the measurements mean

- **Tests passed** includes checks for unavailable decoders. A missing decoder must produce a playback error and allow recovery to the next valid recording. No test in these runs was skipped.
- **Samples played** counts the [16 synthetic files](../tools/make_codec_samples.py) that produced output. [CodecTest](../app/src/androidTest/java/com/suna/player/CodecTest.kt) checks audio position advancement and selected tracks. Video has its own first-frame callback.
- **Watch** measures the interval from just before tapping Watch in Listen mode to the first rendered frame. The [navigation test](../app/src/androidTest/java/com/suna/player/NavigationTest.kt) also inspects the displayed picture. The clock advanced with zero audio underruns and zero rebuffers during each measured transition.
- **2,000 entries** measures [starting playback at index 1,500](../app/src/androidTest/java/com/suna/player/RecoveryTest.kt) in a queue backed by one MP4. The test moves the current entry, removes 999 others and checks the saved order.
- Each JSON file includes the number of frames mixed in a [one-second crossfade](../app/src/androidTest/java/com/suna/player/TransitionTest.kt) and the time to reach the third, different-rate song. WAV and MP3 use separate queues.

These are single observations on shared host hardware. Timing varies with host load. Use the [performance guide](PERFORMANCE.md) for repeated, minified startup and scrolling measurements. A silent virtual audio route cannot establish listening quality, Bluetooth behavior, output resolution or battery life.

## Decode results

The Android 8.0 image had no FLAC decoder. Its 16-bit and 24-bit FLAC samples produced audio on Android 8.1. [Earlier tests](TEST_REPORT.md#android-8-playback-and-legacy-storage) also caught a crash when the older MP3 decoder switched output formats.

## Repeat a run

Use the [Android setup instructions](../README.md#build-and-install), Python 3 and a single disposable Android device. An instrumentation run installs and removes the app. Start without an existing Suna installation and keep personal data off the device.

```sh
./gradlew :app:connectedDebugAndroidTest
python3 tools/device_report.py
```

Run the [report tool](../tools/device_report.py) immediately, before disconnecting or running another test. It compares Gradle's XML with every case in the last runner log and checks for a complete set of playback samples. Only version, page size, counts and measurements for the known fixtures leave the tool. If the log has rotated, repeat the run. Keep raw logs local.
