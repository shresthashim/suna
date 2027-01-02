# Developer tools

Run commands from the repository root. For normal development start with [the contributing guide](../CONTRIBUTING.md). The report readers and release validators use the Python standard library. The commands that inspect Android artifacts also require [Android SDK tools](../docs/RELEASE.md#build-and-inspect-locally).

## Check a checkout

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
./gradlew verifyDebug
python3 tools/junit_report.py
```

The Python suite checks test-report parsing, release verification, local Markdown links, images and download references. The link check uses files tracked by Git, so stage new documentation and assets before running it. External URLs are not fetched.

| Tool | Input and result |
| --- | --- |
| [verify_wrapper.py](verify_wrapper.py) | Before running Gradle, checks the wrapper JAR, launchers and distribution settings against the reviewed pins. |
| [capture_library.py](capture_library.py) | Opens the sample collection on a disposable Android 14 emulator and captures the actual Home shelves and Library grid. |
| [upgrade_test.py](upgrade_test.py) | On a fresh Actions emulator, installs Suna 1.3.0, creates a playlist, updates the APK in place and reopens the playlist. |
| [junit_report.py](junit_report.py) | Reads the Gradle XML for both JVM suites. Prints a Markdown table and rejects missing, duplicate, failed or skipped results. |
| [device_report.py](device_report.py) | Checks a [connected or direct run](../docs/COMPATIBILITY.md#run-the-apks-directly) against the running test device and prints a JSON summary. Keep raw device logs private. |
| [import_profiles.py --check](import_profiles.py) | Checks the two [startup and baseline profiles](../docs/PERFORMANCE.md#collect-profiles-on-github) without changing them. Add `--apk` to verify class and method matches. |
| [benchmark_report.py](benchmark_report.py) | Reads an AndroidX benchmark JSON file and writes numeric measurements to a new file. See [performance](../docs/PERFORMANCE.md). |
| [verify_artifacts.py](verify_artifacts.py) | Checks package contents, permissions and signing state after the [debug and release builds](../docs/RELEASE.md#build-and-inspect-locally). |
| [verify_github.py](verify_github.py) | Checks a [downloaded stable APK](../docs/RELEASE.md#verify-a-github-download) against its release version, Git revision, checksum and signing certificate history. |
| [check_site.cjs](check_site.cjs) | Exercises mobile and desktop layouts, links, the demo, widget previews and script-free navigation. Follow [website setup](../docs/WEBSITE.md#check-a-change) for the Node dependency and browser. |

## Regenerate files deliberately

The following tools write assets or project records. Review their diffs separately from application code.

| Tool | Output |
| --- | --- |
| [license_inventory.py](license_inventory.py) | [Release inventory](../docs/DEPENDENCIES.md#reproduce-the-inventory) from the Gradle release report and local POM cache |
| [import_profiles.py](import_profiles.py) | Startup and baseline rules from a [profile collection run](../docs/PERFORMANCE.md#reproduce-a-profile) |
| [make_fixtures.py](make_fixtures.py) | [Sample library](../README.md#try-the-sample-library) in the directory you supply. Requires NumPy and FFmpeg. |
| [make_codec_samples.py](make_codec_samples.py) | Generate [decoder samples](../app/src/androidTest/assets/codecs/) and a matching [audio-only WebM](../app/src/androidTest/assets/transfer/) for the Android test APK. The test compares the saved and source Opus packets. |
| [icons.py](icons.py) and [identity.py](identity.py) | Vector assets and [brand masters](../docs/DESIGN_SYSTEM.md#masters) |

## GitHub Actions

[Verify Suna](../.github/workflows/verify.yml) checks the project, website and Android packages. It also checks every startup and playback profile rule against the current unminified APK. If a code change invalidates a rule, [collect fresh profiles](../docs/PERFORMANCE.md#collect-profiles-on-github) on the same branch. [Android device tests](../.github/workflows/device.yml) builds the APKs before booting one disposable emulator. Neither workflow needs a release key.

```sh
gh workflow run verify.yml --ref main
gh workflow run device.yml --ref main -f suite=tests -f api=34
gh workflow run device.yml --ref main -f suite=tests -f api=26
```

For a fresh startup and playback profile, [select profile collection on API 34](../docs/PERFORMANCE.md#collect-profiles-on-github). Choose **benchmark** on API 34 to collect minified cold and warm startup and library frames. The workflow exports only validated numeric data. Choose **screenoff** to lock the emulator and exercise 20 minutes of listening. Device checks stay separate from ordinary builds.

```sh
gh workflow run device.yml --ref main -f suite=benchmark -f api=34
gh workflow run device.yml --ref main -f suite=screenoff -f api=34
```

Choose API 26, 28, 29, 34 or 37. API 28 uses the stable Google APIs image. The other targets use AOSP, including Android 17 on API 37.0. On API 29 and later, the job first saves and plays synthetic Opus, M4A and WAV recordings without granting library access. It also checks AAC recovery after separate Opus and M4A refusals. It then runs the entire suite. On API 29, the 10,000-row library and recovery tests run in a fresh process on the same emulator with its 16 MiB heap. The [report checker](device_report.py) requires both logs and every expected test exactly once across the two runs.

The standard suite exercises autoplay with local WAV files and three in-memory HLS playlists. It plays real AAC test frames, then disables online music during the next related-song lookup. Language and mood discovery use fixed responses and count requests when switching filters and loading later pages. Android 14 also checks a waveform built from the decoded signal in [player.m4a](../app/src/androidTest/assets/player.m4a), with the project’s own artwork embedded by [make_codec_samples.py](make_codec_samples.py).

API 34 checks Wi-Fi gating on the disposable emulator. After the main suite, a separate pair of instrumentation sessions exercises a progress notification, cancels through its action, leaves a new save active, restarts the app and verifies the paused entry. Download destinations from the system picker must stay out of the journal.

API 34 saves the synthetic Compose search, Discover, daily mixes, language picker, player, timed lyrics, queue, song menu, download manager, format offers, progress, recovery prompts and receipts in `suna-test-screens` for two days. Capture is off by default and only includes the named test content.

To test a reviewed topic branch, replace `main` with its pushed branch name. Inspect each job in [Actions](https://github.com/shresthashim/suna/actions) and include links to the relevant runs in the pull request.

### Check Home and Library cards

The [card regression](../app/src/androidTest/java/com/suna/player/TileTest.kt) compares the rendered artist name with the same line outside the card. It checks square, wide and circular artwork, Nepali script, double-sized text, taps and long presses. The standard Android 14 run saves the test tile.

For full-screen previews, run the **gallery** suite. It uses a fresh emulator in airplane mode, generates eleven items from [the sample collection](make_fixtures.py), opens the grid, plays two tracks and checks both Home shelves. Download `suna-test-screens` within two days. Inspect the bottom-left of the names Juniper, Mira and Anil before using screenshots in the gallery.

```sh
gh workflow run device.yml --ref main -f suite=gallery -f api=34
```

### Verify a public download

The regular suite uses synthetic files. Run the live checks separately on a fresh disposable Android 14 emulator. Each one saves the recording to Music/Suna, turns online music off, checks playback, then deletes its own file. Neither job uploads a recording.

Select **youtube** to exercise the YouTube Music path with the [Big Buck Bunny trailer](https://www.youtube.com/watch?v=GJVwbyAY4Sk) by the [Blender Foundation](https://peach.blender.org/about/) ([CC BY 3.0](https://creativecommons.org/licenses/by/3.0/)). The check looks for a complete recording of approximately 33 seconds with an audio track.

```sh
gh workflow run device.yml --ref main -f suite=youtube -f api=34
```

Select **download** to verify an artist-provided Audius original.

```sh
gh workflow run device.yml --ref main -f suite=download -f api=34
```

The emulator requests a [48-second CC0 test recording](https://audius.co/vocalremoverone/120-bpm-full-vs-drums-only-vs-drumless-48khz-cc0-stem-qa) from Audius. It starts playback, seeks to 24 seconds, checks the advancing playhead, then queues the original in Downloads. It checks the saved WAV against a pinned SHA-256, reads its bit depth, sample rate and channels, and starts local playback after turning online music off. It removes its own test file. The fixture and provider must remain available for this check to pass.

### Verify a signed update

Choose a tag or branch whose commit is embedded in the APK. Set `ASSET_ID` to the numeric release asset ID and `APK_SHA256` to the SHA-256 of the locally verified signed file. Select API 26 for the legacy signer and 28 or higher for the successor.

For a published asset, run the workflow directly. For a draft, the read-only Actions token cannot fetch the file. Run [stage_upgrade.py](stage_upgrade.py) once on the maintainer’s machine. It checks the asset name, digest, host, repository and expiry. It passes a temporary link to the APK through a repository secret specific to that asset. The GitHub credential and signing keys stay on the maintainer’s machine. Only run trusted workflows while the link is available.

```sh
python3 tools/stage_upgrade.py "$ASSET_ID" "$APK_SHA256"
```

Dispatch a separate run for each Android version.

```sh
gh workflow run device.yml --ref "$RELEASE_REF" -f suite=upgrade -f api=34 \
  -f candidate_id="$ASSET_ID" -f candidate_sha256="$APK_SHA256"
```

If only the test tooling has changed since signing, dispatch on the reviewed branch and pass `-f candidate_revision="$SIGNED_COMMIT"`. The job requires the full commit ID, verifies ancestry and compares the app, core, benchmark and Gradle inputs with the signed revision.

The read-only job verifies the pinned 1.3.0 download and the candidate’s [signature, version and source revision](../docs/RELEASE.md#verify-a-github-download) before launching the emulator. It creates a playlist on 1.2.2, updates in place and opens the same playlist after the update. It checks that online music still asks for consent and infinite autoplay starts off. It switches autoplay on, restarts Suna, confirms the saved choice and switches it off again. No signing material is uploaded.

On API 34 and 37 the disposable emulator then enters airplane mode with Wi-Fi off. The check enables online music on that image, confirms Discover offers a retry offline, adds Hindi to Nepali and English, restarts Suna and checks all three languages. Finally it switches online music off.

After the draft jobs finish, remove the link even if a test failed.

```sh
gh secret delete "SUNA_UPGRADE_$ASSET_ID" --repo shresthashim/suna
```
