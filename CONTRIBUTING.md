# Contributing to Suna

Suna is an Android music and video player. A listener can start offline, switch from Watch to Listen and lock the screen without losing the queue. Keep that path working when changing playback, the library or online music.

[Report a bug](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml) · [Suggest a change](https://github.com/shresthashim/suna/issues/new?template=feature-request.yml) · [Report a security issue privately](SECURITY.md)

## Start with a small check

With JDK 21 on your path, run the following from the repository root. The wrapper downloads Gradle and dependencies the first time. On Windows use `gradlew.bat`.

```sh
python3 tools/verify_wrapper.py
./gradlew :core:test
```

The [Kotlin core](core/src/main/kotlin/com/suna/player/) runs without an Android SDK or emulator. For the app, install [the Android SDK packages](README.md#build-and-install) and use the wrapper in this repository. Keep `local.properties` and all signing material local.

Use `./gradlew :core:check` for a coverage report at `core/build/reports/jacoco/test/html/index.html`. The core check requires 95% line and 85% branch coverage across the full Kotlin core. It also runs as part of `verifyDebug`. These thresholds apply only to the JVM core. Android behavior needs the separate app and device tests.

For a Gradle upgrade, verify the wrapper JAR and binary distribution against [Gradle’s published checksums](https://gradle.org/release-checksums/), review both launchers, then update the pins in [verify_wrapper.py](tools/verify_wrapper.py).

## Find the code

| If you are changing | Start with | Check |
| --- | --- | --- |
| Matching, timed lyrics, sound or listening time | [Core](core/src/main/kotlin/com/suna/player/) | [JVM tests](core/src/test/kotlin/com/suna/player/) with fixed inputs |
| Library access, playlists or backups | [Data](app/src/main/java/com/suna/player/data/) | Revoked grants, unavailable files and [Room migrations](app/schemas/) |
| Queue, audio focus or video | [Playback](app/src/main/java/com/suna/player/playback/) | Pause, resume, background playback, Watch and Listen |
| Providers or online playback | [Online](app/src/main/java/com/suna/player/online/) and [request boundaries](docs/ONLINE.md#what-leaves-the-phone) | Online disabled, explicitly enabled, then disabled again |
| Download formats and storage | [YouTube audio](app/src/main/java/com/suna/player/online/YouTubeAudio.kt) and [file writer](app/src/main/java/com/suna/player/data/OriginalStorage.kt) | Run the [format tests](app/src/androidTest/java/com/suna/player/YouTubeRecordingTest.kt) and [Android transfers](tools/README.md). Compare packet contents, cancellation, playback and the provider shown in the menu. |
| A screen or widget | [UI](app/src/main/java/com/suna/player/ui/), [design](app/src/main/java/com/suna/player/design/) or [launcher](app/src/main/java/com/suna/player/launcher/) | Inspect the running app, including a narrow screen and larger text |
| Performance or startup | [Benchmark](benchmark/) | Follow the [measurement guide](docs/PERFORMANCE.md) on a dedicated device |
| Download page | [Site](site/) | [Browser checks](docs/WEBSITE.md#check-a-change) and both APK links |

See [architecture](docs/ARCHITECTURE.md) for ownership and [the documentation index](docs/README.md) for guides and past results.

## Test a change

Choose the checks that exercise the change. Run the commands separately on a small machine.

```sh
./gradlew verifyDebug
python3 -m unittest discover -s tools -p 'test_*.py'
```

`verifyDebug` runs the core and app JVM tests, Android debug lint and both debug APK builds. Use `python3 tools/junit_report.py` to see the results from both JVM suites. Tooling checks use Python 3.10+ and the standard library. For build, dependency, packaging or native library changes, also run [the unsigned release checks](docs/RELEASE.md#build-and-inspect-locally).

**Use a dedicated emulator or test device for connected tests.** The runner installs and removes Suna. Keep your personal installation separate. Run `./gradlew :app:connectedDebugAndroidTest` or [install the prebuilt APKs](docs/COMPATIBILITY.md#run-the-apks-directly) after Gradle exits.

Maintainers can run [Verify Suna](https://github.com/shresthashim/suna/actions/workflows/verify.yml) or [Android device tests](https://github.com/shresthashim/suna/actions/workflows/device.yml) from **Actions → Run workflow** on a reviewed branch. Both workflows run on demand with read-only repository access. They do not publish builds. Include run links and any outstanding hardware checks in the pull request.

## Preserve the listener’s choices

- Keep local listening available without a network. Only an explicit online action after opt-in may contact the selected provider. Never transmit local searches, personal media, playlists or listening history.
- Keep one Media3 session. Returning to Watch should reuse playback. Check screen lock, background controls and widgets when changing session behavior.
- Use scoped access. Preserve playlist entries across permission changes. For schema changes, include the exported schema, migration and a test starting from a previous version.
- Use fictional examples in screenshots and reports. Leave raw logs, private paths, identifiers and stream URLs out of GitHub.

## Open a pull request

Start a topic branch from current `main`. Keep commits focused and explain the user-visible effect or the engineering problem. Add a regression test for a bug when feasible. Update the relevant guide if setup or behavior changes.

Before opening the PR, review `git status --short` and `git diff --check origin/main...HEAD`. Include the commands you ran, results and anything still unverified. For a UI change, include a screenshot with sample media and the device or emulator API level. Follow the [community guidelines](CODE_OF_CONDUCT.md) when giving and receiving feedback.
