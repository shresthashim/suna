# Verification record

Start with the [Android playback checks](COMPATIBILITY.md) for comparable results across versions. The dated checkpoints below record what changed and which checks ran at each stage. Test totals grew as new cases were added.

- [Suna 1.4.0 on GitHub](#suna-140-on-github) · [Signed updates](#signed-updates-from-130) · [Mobile links](#mobile-downloads-for-suna-140)
- [Mixes, playback and downloads on Android](#mixes-playback-and-downloads-on-android) · [Live catalog and CC0 checks](#live-catalog-and-cc0-checks) · [Screen-off playback](#screen-off-playback-on-android-14)
- [Suna 1.3.0 on GitHub](#suna-130-on-github) · [Signed updates](#signed-updates-from-122) · [Mobile links](#mobile-downloads-for-suna-130) · [Discovery, autoplay and transfers on Android](#discovery-autoplay-and-transfers-on-android) · [Live music and file checks](#live-music-and-file-checks)
- [Suna 1.2.2 on GitHub](#suna-122-on-github) · [Signed updates](#signed-updates-from-121) · [Mobile links](#mobile-downloads-for-suna-122) · [Download recovery on Android](#download-recovery-on-android) · [Live file requests](#live-file-requests-and-aac)
- [Suna 1.2.1 on GitHub](#suna-121-on-github) · [Signed updates](#signed-updates-from-120) · [Mobile links](#mobile-downloads-for-suna-121) · [Android playback](#parallel-downloads-on-android) · [Download speed and audio quality](#download-speed-and-audio-quality)
- [Suna 1.2.0 on GitHub](#suna-120-on-github) · [Signed updates](#signed-updates-from-110) · [Mobile links](#mobile-downloads-for-suna-120) · [YouTube Music downloads](#saving-youtube-music-audio) · [Source audio checks](#source-quality-and-live-transfers)
- [Suna 1.1.0 on GitHub](#suna-110-on-github) · [Signed updates](#android-playback-and-upgrades) · [Live download](#public-audius-transfer-on-android-14) · [Mobile links](#mobile-downloads-for-suna-110)
- [Suna 1.0.0 on GitHub](#suna-100-on-github) · [Two online catalogs](#two-online-catalogs-on-android-14) · [Installable preview](#installable-preview) · [Discovery and day replay](#discovery-and-day-replay) · [Online playback](#optional-online-music-on-android-12) · [Six widgets](#home-screen-widgets-on-android-12)
- [Picture, captions and screen changes](#surface-transitions-and-captions) · [Minimizing a video](#minimizing-a-video) · [Formats](#format-checks)
- [Permissions and recovery](#permissions-document-selection-and-storage-recovery) · [Limited access](#guidance-for-limited-libraries) · [SD cards](#removable-storage) · [Changing media IDs](#reconnecting-a-card-on-android-81)
- [Mixed playlists](#mixed-playlist-editing) · [Shuffle and Play next](#play-next-during-shuffle) · [Power and interruptions](#power-interruptions-and-output)
- [Large collections](PERFORMANCE.md#runtime-pass) · [Startup measurements](PERFORMANCE.md) · [Release checks](RELEASE.md)

## Suna 1.4.0 on GitHub

[Stable APK](https://github.com/shresthashim/suna/releases/download/v1.4.0/suna.apk) · [Source `0dd0093`](https://github.com/shresthashim/suna/commit/0dd009339af7f3c2da6a6965ec5962290349f34f) · [Release notes](https://github.com/shresthashim/suna/releases/tag/v1.4.0) · [Android checks](#mixes-playback-and-downloads-on-android)

The [app changes](https://github.com/shresthashim/suna/pull/83) and [artist name fix](https://github.com/shresthashim/suna/pull/84) merged on 2 January 2027. The signed APK is `com.suna.player` version 1.4.0, code 10, **3,664,461 bytes**. The [GitHub verifier](../tools/verify_github.py) confirmed the version, optimized manifest, source revision, native alignment, update capabilities and expected certificates from API 26 through 37.

```text
9b16ca6450df92f332a5f664402790e6a284f8fe909d9a55f35b4c028da4ec81  suna.apk
```

The [pre-merge build](https://github.com/shresthashim/suna/actions/runs/53272453918) passed 27 core and 173 app JVM tests, 52 repository checks, lint, profile validation and package inspection. The local build on the merge commit produced a 3,654,053-byte unsigned APK and an 8,221,094-byte Android App Bundle. Both passed inspection. The [startup and baseline profiles](PERFORMANCE.md#suna-140-playback-profiles) matched the minified profile APK. The dependency inventory contained 146 release coordinates.

The [merge build](https://github.com/shresthashim/suna/actions/runs/53274412329) repeated both JVM suites, lint, profile matching and package inspection on the release revision. All 55 repository tests passed on GitHub and from the local source archive. The website update added a 56th check.

### Signed updates from 1.3.0

The [in-place update test](../tools/upgrade_test.py) starts with the published 1.3.0 APK, skips onboarding, creates a playlist and installs the signed 1.4.0 APK over it. It checks the Android UID, offline default, playlist, onboarding and autoplay setting after restart. The Android 14 and 17 jobs also switch to airplane mode for the Discover retry, saved languages, Made for You entry, Wi-Fi preference and online opt-out.

| Android · API | Update from 1.3.0 |
| --- | --- |
| 8.0 · 26 | [Passed](https://github.com/shresthashim/suna/actions/runs/53274546251) |
| 9 · 28 | [Passed](https://github.com/shresthashim/suna/actions/runs/53274549649) |
| 10 · 29 | [Passed](https://github.com/shresthashim/suna/actions/runs/53274552775) |
| 14 · 34 | [Passed](https://github.com/shresthashim/suna/actions/runs/53274538167) |
| 17 · 37 | [Passed](https://github.com/shresthashim/suna/actions/runs/53274542309) |

### Mobile downloads for Suna 1.4.0

GitHub published [1.4.0](https://github.com/shresthashim/suna/releases/tag/v1.4.0) as the latest stable release on 2 January 2027. The signed-out check followed the release page redirect and fetched the APK and checksum through both the latest and versioned URLs. Both APKs matched all 3,664,461 bytes of the signed file. Both checksum files matched the release copy. The update notices on the eight older releases keep the original notes and assets.

The [website build](https://github.com/shresthashim/suna/actions/runs/53274680868) passed all 56 repository checks, the Chrome test, JVM tests, lint and package inspection.

In local testing, Chromium 159, Firefox 162 and WebKit 27.2 passed the layout and playback checks. A separate axe-core 4.14.1 pass at widths of 390 and 1,280 pixels covered the main page, Discover, transfers, mixes, player gestures, lyrics, expanded questions and video dialog. It reported no violations of the selected WCAG A and AA rules. Several layered backgrounds needed a separate contrast check.

The download section’s small text reached 4.26:1 over the decorative grooves at 768 pixels. Lightening the text raised the lowest sampled ratio to 5.74:1 across 379 rendered lines at 19 widths. The sample covered the introduction, selected Online control and install section in Chromium. It compared the CSS text color to the background at each letter. Manual screen reader testing remains open.

The [website checks](WEBSITE.md#check-a-change) exercise the two APK buttons, three descriptions, both phone edges, keyboard and pointer controls, screenshot dimensions and script-free fallback. The mobile download check compares the bytes of each file with the signed APK.

After [deployment](https://github.com/shresthashim/suna/actions/runs/53275951945), Chromium 159, Firefox 162 and WebKit 27.2 passed the same checks on the [live website](https://shresthashim.github.io/suna/). Each engine covered 16 viewport sizes from 320 to 1,920 pixels wide. All 36 public files matched the published source. The hero and both description tags matched the previous site. Both QR codes decoded to the latest release URL.

On the first mobile check, GitHub briefly showed the previous version in the rendered README. Once it showed 1.4.0, Chromium with touch enabled at 390 × 844 opened both website buttons, four README links including the one under the QR code, and the direct release link. All seven taps downloaded the signed APK byte for byte without a GitHub session. The public download also passed [certificate and revision checks](RELEASE.md#verify-a-github-download) on API levels 26–37. This browser test used an Android user agent on Linux.

## Mixes, playback and downloads on Android

The five Android runs on 2 January 2027 used the same [1.4.0 app and instrumentation](https://github.com/shresthashim/suna/commit/2a74e82d0c2b0ddf7304a0b19c14207453e2dda3). Each used a disposable Android emulator. The [report checker](../tools/device_report.py) requires a start and successful finish for every expected method. Some scenarios return early on unsupported versions. For example, the Music destination requires API 29, and changing the Wi-Fi radio and testing notification permission are limited to the designated API 34 job.

| Android · API | Tests | Samples with audio | First video frame | 2,000-item queue | Measurements |
| --- | --- | --- | --- | --- | --- |
| 8.0.0 · 26 | [111/111](https://github.com/shresthashim/suna/actions/runs/53272436544) | 11/16 | 244 ms | 600 ms | [JSON](measurements/connected/api26-1.4.0.json) |
| 9 · 28 | [111/111](https://github.com/shresthashim/suna/actions/runs/53272441987) | 13/16 | 561 ms | 1096 ms | [JSON](measurements/connected/api28-1.4.0.json) |
| 10 · 29 | [111/111](https://github.com/shresthashim/suna/actions/runs/53272439363) | 13/16 | 219 ms | 392 ms | [JSON](measurements/connected/api29-1.4.0.json) |
| 14 · 34 | [111/111](https://github.com/shresthashim/suna/actions/runs/53272433676) | 13/16 | 555 ms | 1383 ms | [JSON](measurements/connected/api34-1.4.0.json) |
| 17 · 37 | [111/111](https://github.com/shresthashim/suna/actions/runs/53272444675) | 13/16 | 910 ms | 458 ms | [JSON](measurements/connected/api37-1.4.0.json) |

[Android 14](https://github.com/shresthashim/suna/actions/runs/53272433676) also tested the following paths.

- The [artist name test](../app/src/androidTest/java/com/suna/player/TileTest.kt) compares a tile with the same text outside the card. The [old rounded container](https://github.com/shresthashim/suna/actions/runs/53272403860) dimmed or removed 13 pixels in “Asha”. The corrected tile lost zero pixels on all five images. The test includes Nepali script, double-sized text, taps and long presses. A [separate Android 14 run](https://github.com/shresthashim/suna/actions/runs/53272789621) captured Recently played, Recommended songs and the Library grid after playing sample recordings in airplane mode.
- **Discover and Made for You**. [OnlineSearchTest](../app/src/androidTest/java/com/suna/player/OnlineSearchTest.kt) exercised the first 24 results, the continuation, mood selection, animated placeholders, daily mixes and retry. The [JVM suite](../app/src/test/java/com/suna/player/LanguageMixTest.kt) uses fixed dates and records which search terms reach each fake service. It checks that old selections cannot overwrite a new mix and that repeated pages stop loading.
- **Now Playing**. [AutoplayTest](../app/src/androidTest/java/com/suna/player/AutoplayTest.kt) verified the tint of a real embedded JPEG, decoded signal peaks, touch and accessibility seeking, timed lines and swipes on both players. [ContrastTest](../app/src/test/java/com/suna/player/ContrastTest.kt) sampled 216 cover colors for each theme and accent, including the lyric panel and mini-player progress indicator.
- **Downloads**. [DownloadTest](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) covered background progress while the activity is stopped, duplicate and queue limits, pause, cancellation, failed files within a batch, Wi-Fi only, file bytes and opt-out. The workflow first verified notification cancellation on a fresh install. A second instrumentation process then reopened a pending Music entry paused, without the queued document grant. Opt-out cleared the journal.
- **Temporary outages**. Controlled responses exercised segment recovery, a transient catalog error, cache expiry, a failed continuation, repeated cursors and cancellation during opt-out. The file fixtures used generated WAV, WebM/Opus, M4A and AAC. The regression suite injects connection, API and storage failures without using live songs.

### Live catalog and CC0 checks

A metadata-only check on 2 January requested two public YouTube Music search pages per language. “Nepali songs” returned 29 entries then 20, with 18 new identifiers. “English pop hits” returned 30 then 30, with 15 new identifiers. Both cursors advanced. These samples describe the responses at the time. The repeatable Android suite uses synthetic responses and audio for YouTube playback and downloads.

A separate [Android 14 run](https://github.com/shresthashim/suna/actions/runs/53269130530) played a [CC0 test recording](https://audius.co/vocalremoverone/120-bpm-full-vs-drums-only-vs-drumless-48khz-cc0-stem-qa) on Audius, sought to 24 seconds and checked that playback advanced past 25 seconds. The transfer service then saved the original WAV to Music. The byte count was 9,216,078. The SHA-256 matched the pinned fixture, with stereo, 16-bit and 48 kHz reported. With online music off and without a library grant, the saved file played locally.

The [final Android 14 run](https://github.com/shresthashim/suna/actions/runs/53274734058) repeated the Audius stream, seek, download and offline replay on the release revision. A [separate YouTube test](https://github.com/shresthashim/suna/actions/runs/53274737763) on a hosted emulator stopped at a sign-in response before any file transfer. That run could not verify a live YouTube save on Android.

On a Linux computer, the same revision’s Kotlin client could open the [Big Buck Bunny trailer](https://www.youtube.com/watch?v=GJVwbyAY4Sk) by the [Blender Foundation](https://peach.blender.org/about/). The test timed each save from the second recording lookup through closing the file. FFmpeg decoded the three files without errors at 44.1 kHz in stereo. The two M4A files matched byte for byte.

| Trailer save | File size | Time on one connection |
| --- | ---: | ---: |
| M4A | 535,702 bytes | 16.575 s |
| M4A with Fast Download | 535,702 bytes | 0.388 s |
| AAC | 529,936 bytes | 1.605 s |

These are single observations in that order. The service offered M4A and AAC for this trailer. The Opus tests used generated audio.

[Startup and scrolling samples](PERFORMANCE.md#android-14-launch-and-scrolling) and [compatibility by release](COMPATIBILITY.md) give the scope of these measurements. No phone was attached for this release. Bluetooth and headphone checks were outside this pass.

### Screen-off playback on Android 14

[ScreenOffTest](../app/src/androidTest/java/com/suna/player/ScreenOffTest.kt) repeats a generated MP4 in Listen mode. It puts the emulator display to sleep and checks the player every ten seconds. Each check requires the same session, a stopped activity, an advancing playhead and no player error. The video track, waveform and level meter must stay off.

The [first 20-minute run](https://github.com/shresthashim/suna/actions/runs/53267165239) passed all 120 checks. In 1,200,147 ms the playhead reached 1,201,036 ms across 100 repeats, including playback before the first observation. Process CPU time increased by 41,840 ms. Proportional set size went from 161,483 to 163,258 KiB. These are process observations on a virtual device. Power draw and manufacturer background limits still need a physical phone.

The [final app run](https://github.com/shresthashim/suna/actions/runs/53272447706) passed another 120 checks with the Android 14 screen asleep for 1,200,148 ms. The playhead reached 1,201,042 ms after 100 repeats. Process CPU increased by 54,802 ms. Proportional set size went from 161,611 to 162,779 KiB. The same Media3 session kept playing, with the video track, waveform and level meter disabled. This used a local video in Listen mode. An online stream on a physical phone still needs a separate long-duration test.

## Suna 1.3.0 on GitHub

[Stable APK](https://github.com/shresthashim/suna/releases/download/v1.3.0/suna.apk) · [Source `a32453a`](https://github.com/shresthashim/suna/commit/a32453a640987222ed998aa7385c5b443e8d1940) · [Release notes](https://github.com/shresthashim/suna/releases/tag/v1.3.0) · [Android checks](#discovery-autoplay-and-transfers-on-android)

The signed APK is `com.suna.player` version 1.3.0, code 9, **3,615,309 bytes**. The [release verifier](../tools/verify_github.py) checked package identity, source revision, alignment, certificates and update lineage across Android API levels 26 to 37. All 272 entries matched the unsigned local APK. The draft, the five signed update tests and the public release used the same file.

```text
7c797a95cca059ac5b6889b0c9e5ff5dc4f84ab2ff578b1405df79124e56095e  suna.apk
```

The [release build](https://github.com/shresthashim/suna/actions/runs/53256758866) passed 27 core and 155 app JVM tests, 50 repository checks, Android lint, browser checks, profile matching, APK inspection and Android App Bundle verification. Local debug and release lint reported zero warnings and errors, with one shortcut hint each. [Profile verification](PERFORMANCE.md#suna-130-playback-profiles) matched all startup and baseline rules. Compared with the public 1.2.2 APK, only the version name and code changed in the manifest. All four database schemas and 146 dependency coordinates stayed the same.

The local unsigned APK measured 3,604,765 bytes and the hosted unsigned APK measured 3,604,773 bytes. Both passed package inspection. Use the signed APK digest above for public downloads.

### Signed updates from 1.2.2

Each job verified the signed candidate and the pinned 1.2.2 APK before installation. On a disposable x86_64 emulator, the [upgrade test](../tools/upgrade_test.py) finished onboarding and created a playlist on 1.2.2. After the in-place update, the Android UID stayed the same, the playlist opened and Suna still asked for online consent. Autoplay started off, stayed on across a process restart when enabled and switched off again.

The [extended upgrade test](https://github.com/shresthashim/suna/blob/687874cfdf488f4487db652f6dd78b4606617149/tools/upgrade_test.py) on Android 14 and 17 used airplane mode with Wi-Fi disabled. It confirmed that Discover offered a retry, added Hindi to the Nepali and English mix, restarted the signed app, checked all three saved languages and switched online music off.

| Android · API | Signed update |
| --- | --- |
| 8.0 · 26 | [Passed](https://github.com/shresthashim/suna/actions/runs/53258387087) |
| 9 · 28 | [Passed](https://github.com/shresthashim/suna/actions/runs/53258391415) |
| 10 · 29 | [Passed](https://github.com/shresthashim/suna/actions/runs/53258394875) |
| 14 · 34 | [Passed](https://github.com/shresthashim/suna/actions/runs/53258379474) |
| 17 · 37 | [Passed](https://github.com/shresthashim/suna/actions/runs/53258383326) |

Physical device checks remain open. See the [phone checklist](RELEASE.md#on-device-checks) and [live transfer results](#live-music-and-file-checks).

### Mobile downloads for Suna 1.3.0

The latest release redirected to [1.3.0](https://github.com/shresthashim/suna/releases/tag/v1.3.0). The latest and version-specific APKs and checksum files matched the draft byte for byte. The downloaded copy passed the GitHub release verifier again. Five earlier stable releases and both previews link to the latest version and keep their original assets.

In signed-out Chromium at 393 × 852 with touch input, all seven downloads matched the verified file. Four came from the README, two from the website and one from the release page. Both QR codes decoded to the latest release URL.

[GitHub Pages](https://github.com/shresthashim/suna/actions/runs/53259235786) published [the website](https://github.com/shresthashim/suna/commit/5d85607620d01290d0c6816a7fcf449f02d4c872) from the [merged site directory](https://github.com/shresthashim/suna/tree/691b17bfa49086a02edddf3117da77aeb082dc32/site). All 34 website URLs and 34 GitHub files checked matched their local copies. The expanded suite of 52 repository tests passed with the new upgrade checks and screenshot comparisons.

Chromium 159, Firefox 162 and WebKit 27.2 passed the [browser checks](WEBSITE.md#check-a-change) locally and on the live page. The layout checks covered 16 screen sizes from 320 to 1,920 pixels wide. Other checks included the hero copy, phone edges, keyboard and touch controls, the new feature tour, the FAQ screenshots, the video demo, widgets and links with JavaScript disabled.

An axe-core 4.14.1 scan found zero violations in 12 states across three widths and flagged contrast for manual review. The first comparison was unstable during resizing. We opened a fresh page at each of 52 widths, waited for fonts and the matching sky image to load, then compared the hero lettering with its background. The lowest sampled contrast ratio was 5.67 to 1 at 719 pixels wide. This covers a subset of accessibility needs.

## Discovery, autoplay and transfers on Android

On 2 January 2027, five x86_64 emulator runs used the same [app and tests](https://github.com/shresthashim/suna/commit/482dac0637a7a58d0f81acbd4c2727c76328f2ff). Each passed 94 cases. The [report checker](../tools/device_report.py) compared the instrumentation output with the runner log and the expected tests. The figures below describe individual emulator runs. They do not predict phone performance.

| Android · API | Tests | Samples with audio | First video frame | 2,000-item queue | Measurements |
| --- | --- | --- | --- | --- | --- |
| 8.0 · 26 | [94/94](https://github.com/shresthashim/suna/actions/runs/53255692938) | 11/16 | 322 ms | 497 ms | [JSON](measurements/connected/api26-1.3.0.json) |
| 9 · 28 | [94/94](https://github.com/shresthashim/suna/actions/runs/53255696013) | 13/16 | 533 ms | 994 ms | [JSON](measurements/connected/api28-1.3.0.json) |
| 10 · 29 | [94/94](https://github.com/shresthashim/suna/actions/runs/53255699223) | 13/16 | 235 ms | 756 ms | [JSON](measurements/connected/api29-1.3.0.json) |
| 14 · 34 | [94/94](https://github.com/shresthashim/suna/actions/runs/53255175976) | 13/16 | 510 ms | 1490 ms | [JSON](measurements/connected/api34-1.3.0.json) |
| 17 · 37 | [94/94](https://github.com/shresthashim/suna/actions/runs/53255702888) | 13/16 | 748 ms | 503 ms | [JSON](measurements/connected/api37-1.3.0.json) |

- **Recommended songs.** [Home and queue tests](../app/src/androidTest/java/com/suna/player/AutoplayTest.kt) opened the local shelf with online music off, then hid it. The [ranking tests](../app/src/test/java/com/suna/player/RecommendationTest.kt) cover artist variety, favorites, history and filtering.
- **Languages.** [Compose](../app/src/androidTest/java/com/suna/player/OnlineSearchTest.kt) verified that opening Online music alone made no Discover request. Nepali, English and Hindi took three requests across tab changes and reopening Discover. At double font scale the picker reached German and Cancel preserved all three choices. [Mix tests](../app/src/test/java/com/suna/player/LanguageMixTest.kt) exercised duplicate results, partial failure, retry and opt-out.
- **Infinite autoplay.** The queue tests covered two natural transitions, saved state, shuffle, repeat, A–B loop, sleep, manual additions, duplicate rows, 27 successive skips and removing a suggestion. A separate [streaming test](../app/src/androidTest/java/com/suna/player/StreamingAutoplayTest.kt) played three synthetic HLS recordings through Media3. Turning off online music cancelled the pending fourth lookup. The test supplied AAC frames in memory.
- **Fast Download.** [UI and storage tests](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) checked both switch states across new dialogs, switching formats, speed, time left and cancellation. A range request received a simulated HTTP 416. A single complete M4A request succeeded, the file played offline and the preference stayed on. On API 29 and higher a fresh install also saved and played Opus, M4A, AAC and WAV without access to the library. The [meter tests](../app/src/test/java/com/suna/player/DownloadMeterTest.kt) include unknown totals and retry resets.
- **Regression coverage.** Android 10 used a separate process on the same 16 MiB heap emulator for large libraries and queue recovery. The [Android 14 captures](GALLERY.md#discover-and-keep-listening) show fictional titles and generated audio.

### Live music and file checks

A separate local harness called the debug build’s Kotlin music client on Ubuntu 24.04 using JDK 21. All 20 preset searches returned 16 to 24 eligible songs each. The first three languages produced 24 distinct IDs, eight each for Nepali, English and Hindi. These counts check retrieval and mixing. The service determines language matches. Four successive related-song lookups on **each** of YouTube Music and Audius returned a fresh same-service pick each time. Turning online access off blocked the next request.

The [Blender Foundation trailer](https://www.youtube.com/watch?v=GJVwbyAY4Sk) for [Big Buck Bunny](https://peach.blender.org/about/) provided a short public sample. Seven streamed AAC segments produced 1,399 frames of 44.1 kHz stereo audio in ffprobe. Separate file requests sent bytes into a digest without retaining a copy. Elapsed times include transfer after format selection. They vary by recording, server and connection.

| File | Received | Elapsed | Check |
| --- | ---: | ---: | --- |
| M4A · Fast Download off | 535,702 bytes | 16.549 s | The meter returned speed and remaining time. |
| M4A · Fast Download on | 535,702 bytes | 1.112 s | Same SHA-256 as the single request, without a restart. |
| AAC · same trailer | 529,936 bytes | 1.687 s | Finished the full playlist. |
| [Audius CC0 WAV](https://audius.co/vocalremoverone/120-bpm-full-vs-drums-only-vs-drumless-48khz-cc0-stem-qa) | 9,216,078 bytes | 4.050 s | Matched the original’s pinned SHA-256. |

Both M4A requests produced `3f1ae492f864c787df76bf9a3332a0cf9730dc7928b7ee74a56970e02612e596`. The fast transfer finished before a useful time estimate appeared. The trailer offered no direct Opus file in this check. The Android suite used generated Opus audio.

The live [Android 14 Audius run](https://github.com/shresthashim/suna/actions/runs/53253898119/attempts/2) verified the original and started local playback after switching online music off. Its first runner could not resolve the service host. The [Android 14 YouTube Music request](https://github.com/shresthashim/suna/actions/runs/53253901179) required sign-in before the save. The successful Ubuntu transfers and the Android fixture tests are separate from that live request. No physical phone was connected.

## Suna 1.2.2 on GitHub

[Stable APK](https://github.com/shresthashim/suna/releases/download/v1.2.2/suna.apk) · [Source `4e43ca4`](https://github.com/shresthashim/suna/commit/4e43ca47a44ed1178bca3ca8c8886f366b893914) · [Release notes](https://github.com/shresthashim/suna/releases/tag/v1.2.2) · [Download recovery](#download-recovery-on-android)

The signed APK is `com.suna.player` version 1.2.2, code 8, **3,598,813 bytes**. The [release verifier](../tools/verify_github.py) checked the source revision, package, file alignment, certificates and signing history for Android API levels 26 through 37. All 270 package entries matched the local unsigned build. The five update checks and the public release used the same file.

```text
323c769ba10a70918936e36c45bb54b86a624048436f8f7916169504d00b9ccb  suna.apk
```

The [release build](https://github.com/shresthashim/suna/actions/runs/53163910995) passed 27 core and 141 app JVM tests, 48 repository checks, Android lint, browser checks, profile matching, APK inspection and Android App Bundle verification. Local debug and release lint each reported one shortcut hint with zero warnings and zero errors. The [profile checks](PERFORMANCE.md#suna-122-playback-profiles) matched all startup and baseline rules. The Android manifest differs from 1.2.1 only in the version and code. All four database schemas and 146 dependency coordinates are unchanged.

The local unsigned APK measured 3,587,253 bytes and the hosted unsigned APK measured 3,587,261 bytes. Both passed package inspection. The two build environments produced different unsigned archives. Use the signed APK digest above for public downloads.

### Signed updates from 1.2.1

Each [upgrade test](../tools/upgrade_test.py) verified the signed draft, installed the published 1.2.1 on a clean x86_64 emulator, completed onboarding and created a playlist. After updating to 1.2.2, the app retained its Android UID, opened the playlist and kept onboarding complete. The online catalog continued to ask for consent.

| Android · API | Signed update |
| --- | --- |
| 8.0 · 26 | [Passed](https://github.com/shresthashim/suna/actions/runs/53164060521) |
| 9 · 28 | [Passed](https://github.com/shresthashim/suna/actions/runs/53164064337) |
| 10 · 29 | [Passed](https://github.com/shresthashim/suna/actions/runs/53164067801) |
| 14 · 34 | [Passed](https://github.com/shresthashim/suna/actions/runs/53164071283) |
| 17 · 37 | [Passed](https://github.com/shresthashim/suna/actions/runs/53164075578) |

Physical device checks remain open. See [the phone checklist](RELEASE.md#on-device-checks) and [live transfer results](#live-file-requests-and-aac).

### Mobile downloads for Suna 1.2.2

The [latest release](https://github.com/shresthashim/suna/releases/latest) redirected to 1.2.2. Both the versioned and latest URLs returned identical APK and checksum files. The downloaded APK matched the draft byte for byte and passed the GitHub verifier again. All four older stable releases and both previews link to the new download and keep their own assets.

A signed-out Chromium session emulated a 393 × 852 Android touch screen and tapped four links in the [README](https://github.com/shresthashim/suna), both buttons on the [website](https://shresthashim.github.io/suna/) and the [release download](https://github.com/shresthashim/suna/releases/tag/v1.2.2). Each tap saved `suna.apk`. All seven files matched the 3,598,813-byte signed APK byte for byte. The README and desktop site QR codes both decoded to the latest release.

The [Pages deployment](https://github.com/shresthashim/suna/actions/runs/53165295916) published the [website](https://github.com/shresthashim/suna/commit/e839f68ea840ed2c9096c40606b32fea349ce580) from [the merged site directory](https://github.com/shresthashim/suna/tree/c76283b5dc5fc8a8cbf2e8d02c0ce399e3207a37/site). All 29 public website URLs checked matched the repository, including the root and index page. Another 16 GitHub file checks covered the guides, screenshots, release art and QR image.

[Browser checks](WEBSITE.md#check-a-change) passed in Chromium 159, Firefox 162 and WebKit 27.2 locally and on the live website. They covered 14 viewport sizes from 320 to 1,920 pixels wide, phone edges, the download preview, navigation, widget controls, video, FAQ and links with JavaScript disabled. A separate Chromium check with the download preview and recovery question open found no horizontal overflow at 12 sizes.

## Download recovery on Android

The [build check](https://github.com/shresthashim/suna/actions/runs/53160752739) passed 168 JVM tests, lint, profile matching, website checks and package inspection. The five x86_64 emulator runs below used the same Android code and test fixtures.

The [download tests](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) give the real client synthetic Opus, M4A and AAC sources. Both direct formats start with one full request, even when the range reader is available. A separate test switches on **Parallel download**, requires two ranges and checks the resulting M4A byte for byte. A deliberately stale 90-second search label cannot override the two-second recording supplied by the player.

Two tests reproduce a file refusal after confirmation. One returns HTTP 403 for Opus and one for M4A. Before a second confirmation, the app must show the same song, remove the declined format, select AAC, leave the original destination empty and make zero playlist or segment requests. Both tests compare the saved AAC bytes and start playback with online music off. On Android 10 and later the tests also run on a fresh install without granting library access. Android 8 and 9 use separate documents for the failed and successful saves.

The [playlist tests](../app/src/androidTest/java/com/suna/player/YouTubeRecordingTest.kt) reject a different recording, a foreign host, an encrypted or incomplete playlist and a length mismatch. The [failure tests](../app/src/test/java/com/suna/player/DownloadFailureTest.kt) distinguish a declined file from a sign-in requirement, a rate limit and a storage error. Denied segments, truncated frames, mismatched duration and cancellation leave the test document empty.

| Android · API | Tests | Samples with audio | First video frame | 2,000-item queue | Measurements |
| --- | --- | --- | --- | --- | --- |
| 8.0 · 26 | [86/86](https://github.com/shresthashim/suna/actions/runs/53161882146) | 11/16 | 265 ms | 506 ms | [JSON](measurements/connected/api26-1.2.2.json) |
| 9 · 28 | [86/86](https://github.com/shresthashim/suna/actions/runs/53161885783) | 13/16 | 523 ms | 385 ms | [JSON](measurements/connected/api28-1.2.2.json) |
| 10 · 29 | [86/86](https://github.com/shresthashim/suna/actions/runs/53162805485) | 13/16 | 273 ms | 498 ms | [JSON](measurements/connected/api29-1.2.2.json) |
| 14 · 34 | [86/86](https://github.com/shresthashim/suna/actions/runs/53161878723) | 13/16 | 312 ms | 791 ms | [JSON](measurements/connected/api34-1.2.2.json) |
| 17 · 37 | [86/86](https://github.com/shresthashim/suna/actions/runs/53161889433) | 13/16 | 507 ms | 395 ms | [JSON](measurements/connected/api37-1.2.2.json) |

The first [Android 10 run](https://github.com/shresthashim/suna/actions/runs/53160741885) passed the fresh download checks, then exhausted its 16 MiB heap during a 10,000-row library test and later during the 2,000-item queue test. The first [Android 14 run](https://github.com/shresthashim/suna/actions/runs/53160717879) passed the downloads but timed out on the codec test. The [test fixture update](https://github.com/shresthashim/suna/commit/3dbfbb56d27e172530d71e6f09dae33baca78177) limits allocations, releases the original library rows before the database read and adds information about any codec timeout. The library and queue sizes and the eight-second codec deadline stayed the same. The local debug APK had the same digest before and after the test change.

On the [second Android 10 run](https://github.com/shresthashim/suna/actions/runs/53161874567) the library test passed, but the queue ran out of heap later in the suite. The [split run](https://github.com/shresthashim/suna/actions/runs/53162805485) kept the emulator and memory limit. It ran the library and recovery classes in a fresh process, cleared test state, then ran the remaining cases. The [report checker](../tools/device_report.py) compares both logs with the test source and rejects omissions, failures and duplicate cases. This leaves sustained memory use across one long instrumentation session unverified on API 29.

Two separate Android 14 jobs contacted live services. The [Audius check](https://github.com/shresthashim/suna/actions/runs/53161133428) verified the public CC0 WAV and started offline playback. The [YouTube request](https://github.com/shresthashim/suna/actions/runs/53161129250) stopped at sign-in before format selection. The hosted YouTube check did not pass. The successful live YouTube transfers below used Linux. A physical phone was unavailable.

### Live file requests and AAC

On 1 January 2027, a Linux JVM harness exercised the app’s Kotlin clients with Creative Commons recordings. It used compatibility stubs for Android classes required by Media3. FFmpeg checked the outputs independently. Times here include the initial format lookup, confirmation and transfer. They cover separate sessions on one network. They do not predict phone performance or establish why the media host declined a request.

| Recording and client | Result |
| --- | --- |
| Kevin MacLeod’s [Monkeys Spinning Monkeys](https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1400011) · 1.2.1 | Both Opus and M4A appeared in the picker. The server declined the partial and full requests for each. Both ended with HTTP 403 and zero destination writes. |
| Same recording · 1.2.0 transfer code | One request per file. The 2,025,774-byte M4A took 66.279 s. The 2,103,144-byte Opus took 65.142 s. Both decoded for 125 s. |
| Same recording · 1.2.2 | Each direct request received HTTP 403 even without ranges. AAC completed in 4.368 s. Its 18 segments produced 2,037,845 bytes, matching the separate AAC check with the earlier writer. FFmpeg decoded 5,383 stereo frames at 44.1 kHz. |
| Repeat on 1.2.2 · same recording | Both direct files saved with a single request each in a later session. M4A took 63.223 s and matched all 2,025,774 bytes of the 1.2.0 copy. Opus took 65.157 s and produced 2,103,144 bytes. |
| [Blender Foundation trailer](https://www.youtube.com/watch?v=GJVwbyAY4Sk) · 1.2.2 | The default M4A took 17.602 s and the optional parallel transfer took 0.755 s. All 535,702 bytes matched. Seven AAC segments produced a playable 529,936-byte file in 1.912 s. |
| [Big Buck Bunny](https://peach.blender.org/about/) · 1.2.2 | One request read 10,206,682 bytes in 325.659 s including lookup. The resulting 10,061,508-byte Opus decoded through 31,730 packets at 48 kHz stereo, about 634.57 s. |

FFprobe compared all 6,251 Opus packets from the 1.2.0 and 1.2.2 copies. Their payloads, timestamps and durations matched, as did the decoded audio. The 128 Ogg pages differed only in the stream serial number and the corresponding checksums.

The speed switch is off by default. The single-request path avoids partial requests but a provider can still decline the full file. The independently selected AAC recording is another option when available. No temporary addresses, provider credentials or downloaded recordings are included here.

A separate writer test used generated ADTS data with a 32 MiB JVM heap. At 32, 44.1 and 48 kHz, the writer preserved the bytes of all 2,500 segments per run and rejected a duration two seconds too long. Another run wrote 268,296,096 bytes and rejected the next segment, which would have exceeded 256 MiB. This measures the AAC writer in isolation.

## Suna 1.2.1 on GitHub

[Stable APK](https://github.com/shresthashim/suna/releases/download/v1.2.1/suna.apk) · [Source `b250ee3`](https://github.com/shresthashim/suna/commit/b250ee32682071178580ce5cb49bd74f55c8dc16) · [Release notes](https://github.com/shresthashim/suna/releases/tag/v1.2.1)

The signed APK is `com.suna.player` version 1.2.1, code 7, **3,582,429 bytes**. The [GitHub verifier](../tools/verify_github.py) checked the source revision, manifest, alignment and signing lineage across API levels 26 through 37. All 270 entries matched the local unsigned APK. The signed draft, the five update tests and the public download used the same file.

```text
456b1a6803b63810df638662aec5d44e146177e8ff93fe28052ecc4662beb274  suna.apk
```

The [release build](https://github.com/shresthashim/suna/actions/runs/53156344266) passed 27 core and 135 app JVM tests, 47 repository checks, lint, website checks, profile matching, APK inspection and Android App Bundle verification. Debug and release lint reported one shortcut usage hint each, zero warnings and zero errors. The optimized APK passed a strict dump of the refreshed [startup and playback profiles](PERFORMANCE.md#suna-121-playback-profiles). The packaged Android manifest changed only in the version name and code. All four schemas and all 146 dependency coordinates match 1.2.0.

The local unsigned build measured 3,570,869 bytes. The GitHub runner independently built a 3,570,877-byte unsigned APK. Both passed package inspection. The checksum above applies to the signed release. The two build environments did not produce identical unsigned archives.

### Signed updates from 1.2.0

Each [upgrade test](../tools/upgrade_test.py) checked the signed draft against its expected digest and source revision. A clean x86_64 emulator installed the published 1.2.0 APK, passed onboarding, created a playlist and updated to 1.2.1 in place. The Android UID stayed the same, the playlist reopened, onboarding stayed complete and online music remained off.

| Android · API | Signed update |
| --- | --- |
| 8.0 · 26 | [Passed](https://github.com/shresthashim/suna/actions/runs/53156516608) |
| 9 · 28 | [Passed](https://github.com/shresthashim/suna/actions/runs/53156520624) |
| 10 · 29 | [Passed](https://github.com/shresthashim/suna/actions/runs/53156525003) |
| 14 · 34 | [Passed](https://github.com/shresthashim/suna/actions/runs/53156529266) |
| 17 · 37 | [Passed](https://github.com/shresthashim/suna/actions/runs/53156533515) |

[Physical phone checks](RELEASE.md#on-device-checks) remain open for this version.

### Mobile downloads for Suna 1.2.1

The [latest release](https://github.com/shresthashim/suna/releases/latest) redirected to 1.2.1. The stable and version-specific APK and checksum URLs returned files identical to the verified draft. The [GitHub verifier](../tools/verify_github.py) checked the downloaded copy again.

A signed-out Chromium session emulated a 393 × 852 touch screen and tapped four [README](https://github.com/shresthashim/suna) links, both [website](https://shresthashim.github.io/suna/) buttons and the [release page](https://github.com/shresthashim/suna/releases/tag/v1.2.1) download. All seven saved `suna.apk`. Each 3,582,429-byte file matched the signed draft byte for byte.

The QR codes displayed in the README and on the desktop website both decoded to the latest release. The three previous stable pages and two preview pages all linked to 1.2.1. Their tags, release status and original assets stayed intact.

The [Pages deployment](https://github.com/shresthashim/suna/actions/runs/53157898197) published [the site subtree](https://github.com/shresthashim/suna/commit/fab30dbe6bdd85a3bf896a44e6114d187444e0a4) from [the merged source](https://github.com/shresthashim/suna/tree/04b4e2645e5cc6ceeccd9953321943bfb5a13003/site). All 29 public website URLs checked, including the root and index page, matched the repository. Twelve GitHub file checks covered release art, instructions, screenshots, the README, the test report and the QR image.

[Browser checks](WEBSITE.md#check-a-change) passed locally and on the live deployment in Chromium 159, Firefox 162 and WebKit 27.2. They covered 14 viewport sizes between 320 and 1,920 pixels wide, the phone edges, format preview, widget controls, FAQ, video, download buttons and navigation with JavaScript disabled.

## Parallel downloads on Android

On 1 January 2027, [the 1.2.1 download code](https://github.com/shresthashim/suna/commit/e547ac2df0eac64d52c50d272c6e2d5ec065845e) passed 79 tests on each of five x86_64 emulators. The [build](https://github.com/shresthashim/suna/actions/runs/53151937182) passed 162 JVM tests, 47 repository checks, lint, APK and bundle verification.

| Android · API | Tests | Audio samples | First video frame | Queue of 2,000 | Data |
| --- | ---: | ---: | ---: | ---: | --- |
| 8.0 · 26 | [79/79](https://github.com/shresthashim/suna/actions/runs/53153828662) | 11/16 | 353 ms | 831 ms | [JSON](measurements/connected/api26-1.2.1.json) |
| 9 · 28 | [79/79](https://github.com/shresthashim/suna/actions/runs/53153824130) | 13/16 | 1,206 ms | 937 ms | [JSON](measurements/connected/api28-1.2.1.json) |
| 10 · 29 | [79/79](https://github.com/shresthashim/suna/actions/runs/53153817538) | 13/16 | 486 ms | 800 ms | [JSON](measurements/connected/api29-1.2.1.json) |
| 14 · 34 | [79/79](https://github.com/shresthashim/suna/actions/runs/53153808304) | 13/16 | 551 ms | 1,159 ms | [JSON](measurements/connected/api34-1.2.1.json) |
| 17 · 37 | [79/79](https://github.com/shresthashim/suna/actions/runs/53153812929) | 13/16 | 800 ms | 532 ms | [JSON](measurements/connected/api37-1.2.1.json) |

The return from Listen to Watch had zero rebuffers and zero audio underruns in all five runs. The table shows individual emulator observations. The [sample counts](COMPATIBILITY.md#decode-results) reflect device codec support.

- Eight [JVM tests](../app/src/test/java/com/suna/player/AudioRangesTest.kt) covered concurrent reads, the second half finishing first, mismatched source versions, invalid boundaries, short and oversized responses, blocked reads, cancellation, file cleanup and destination errors. Running the group 100 times on the JVM produced 800 passes.
- [Android transfer tests](../app/src/androidTest/java/com/suna/player/WebmAudioTest.kt) exercised ignored ranges, media host errors and a rejected fallback. When the two halves reported different entity tags, the progress counter reset once and only the fresh full response reached the writer. They required a single destination write on success and no retry after sign-in, rate limiting, opt-out or a storage failure. The Opus check compares every encoded audio packet.
- A separate JVM harness limited the Java heap to 64 MiB. It generated 262,144, 16,777,217 and 268,435,456 bytes on demand and checked the assembled data against an independent sequential read. Each run delivered one matching stream, reported the exact byte count and left no staging file. This checked buffering up to the 256 MiB cap without a media decoder or network service.
- The [save and playback tests](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) used small synthetic responses with the range threshold lowered for the fixture. Android 10, 14 and 17 also saved and played three files on clean installations without library access. A separate [Android 14 Audius test](https://github.com/shresthashim/suna/actions/runs/53151969191) checked the public CC0 WAV against its expected bytes and started playback with online music off.

### Download speed and audio quality

A Linux JVM harness called the app’s Kotlin client on a single network. The same 1.2.1 debug code saved the [Blender Foundation trailer](https://www.youtube.com/watch?v=GJVwbyAY4Sk) as a 535,702-byte M4A with the range reader enabled and disabled. Each measurement starts at Save, includes resolving the recording again and ends when the file is closed. The initial format lookup is separate. Run order alternated to reduce the effect of which request went first.

| Run | First method | One request | Two ranges |
| --- | --- | ---: | ---: |
| 1 | Two ranges | 17.678 s | 0.681 s |
| 2 | One request | 16.686 s | 0.643 s |
| 3 | Two ranges | 16.804 s | 0.730 s |
| **Median** | | **16.804 s** | **0.681 s** |

Including format lookup, the medians were 18.518 s and 2.219 s. All six files matched byte for byte. FFmpeg decoded the M4A as 33.04 seconds of stereo AAC at 44.1 kHz. These are observations for one file on one network. They cannot predict speed on a mobile connection.

Other observations used the same JVM client and Android compatibility stubs for Media3. Only synthetic fixtures are in the repository.

- The two-part M4A transfer for Kevin MacLeod’s [Monkeys Spinning Monkeys](https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1400011) took 0.841 s. Its 2,025,774 bytes decoded to 125.04 seconds of stereo AAC. A separate single request returned HTTP 403, so this song has no paired timing.
- Before [the fallback adjustment](https://github.com/shresthashim/suna/commit/592d16336e64439a82acbcf39d5be907e69600b8), a two-part [Big Buck Bunny](https://peach.blender.org/about/) transfer saved a 10,206,682-byte WebM as 10,061,508 bytes of Ogg Opus in 1.629 s. FFmpeg decoded 31,730 packets at 48 kHz. In subsequent Opus checks, the host declined the partial requests and the single full request. The client stopped with no destination writes and no temporary file left.
- The [hosted YouTube Music check](https://github.com/shresthashim/suna/actions/runs/53151395073) on Android 14 received a sign-in request before the transfer. The live YouTube path on a physical phone remains unverified for this version.

## Suna 1.2.0 on GitHub

[Stable APK](https://github.com/shresthashim/suna/releases/download/v1.2.0/suna.apk) · [Source `705f6b0`](https://github.com/shresthashim/suna/commit/705f6b088424474204857f8fa1d32d114c1e9405) · [Release notes](https://github.com/shresthashim/suna/releases/tag/v1.2.0)

The signed `com.suna.player` APK is version 1.2.0, code 6, **3,582,429 bytes**. The [GitHub verifier](../tools/verify_github.py) checked the source revision, version, package, native alignment and signing lineage for APIs 26 through 37. All 270 archive entries matched the unsigned APK.

```text
b8e211f107df1350e7ec7a301d905e47ac06a1706f56d64e86de8407b22ec715  suna.apk
```

The [release build](https://github.com/shresthashim/suna/actions/runs/53137336105) passed 27 Kotlin core tests, 127 app JVM tests, 47 repository tests, lint, APK and bundle inspection, and website checks. Debug and release lint each reported one shortcut usage hint, zero warnings and zero errors. The manifest, four database schemas and [146 release dependencies](DEPENDENCIES.md) match 1.1.0. The optimized APK passed a strict dump of the [refreshed profiles](PERFORMANCE.md#suna-120-playback-profiles).

### Signed updates from 1.1.0

Each [upgrade test](../tools/upgrade_test.py) verified the signed draft APK against its checksum and commit. It installed the public 1.1.0 APK on a disposable x86_64 emulator, skipped onboarding, created a playlist and installed 1.2.0 in place. The app kept its Android UID, opened without repeating onboarding, displayed the online opt-in screen and reopened the playlist.

| Android · API | Signed update |
| --- | --- |
| 8.0 · 26 | [Passed](https://github.com/shresthashim/suna/actions/runs/53137485187) |
| 9 · 28 | [Passed](https://github.com/shresthashim/suna/actions/runs/53137488918) |
| 10 · 29 | [Passed](https://github.com/shresthashim/suna/actions/runs/53137493007) |
| 14 · 34 | [Passed](https://github.com/shresthashim/suna/actions/runs/53137496407) |
| 17 · 37 | [Passed](https://github.com/shresthashim/suna/actions/runs/53137499401) |

Physical device checks remain open for this version. The [device checklist](RELEASE.md#on-device-checks) covers downloads, gestures and hardware controls.

### Mobile downloads for Suna 1.2.0

The [latest release](https://github.com/shresthashim/suna/releases/latest), version-specific APK and latest APK redirects returned version 1.2.0. Both public checksum downloads matched the signed file. The [GitHub verifier](../tools/verify_github.py) also checked the publicly downloaded APK.

Signed-out Chromium emulated a 393 × 852 touch screen. We opened four [README](https://github.com/shresthashim/suna) links, both [website](https://shresthashim.github.io/suna/) buttons and the version-specific [release](https://github.com/shresthashim/suna/releases/tag/v1.2.0) link. All seven clicks produced `suna.apk`. Each file matched the 3,582,429-byte signed draft byte for byte.

Both displayed QR codes decoded to the latest release. The two earlier stable releases and both previews now lead with the current download. Their original assets, tags and release status are unchanged.

[GitHub Pages](https://github.com/shresthashim/suna/commit/370515aaa8420364af4074d55a5cc46c0c948e7e) served the website from [the merged source](https://github.com/shresthashim/suna/tree/ddc885368e9bacaa977bb2c5897376d054bce0e4/site). All 29 site URLs checked, including the root and index page, matched the repository. Ten separate GitHub file checks covered the banner, release instructions, screenshots and QR image.

The [browser checks](WEBSITE.md#check-a-change) passed locally and on the live site in Chromium, Firefox and WebKit. Layout checks covered 14 viewport sizes from 320 to 1,920 pixels wide. Interaction checks covered the phone edges, format chooser preview, controls, video demo, links and use with JavaScript off.

## Saving YouTube Music audio

On 1 January 2027 the [Kotlin transfer code](https://github.com/shresthashim/suna/commit/9b42e07ada9d8989628954afe69f31ab3eed5027) passed 75 instrumented tests on each of five x86_64 emulators. The [Android 14 screens](GALLERY.md#search-and-save-to-your-phone) show the search results, the first action in the song menu, both format choices and the local file.

| Android · API | Tests | Audio samples | First video frame | Queue of 2,000 | Data |
| --- | ---: | ---: | ---: | ---: | --- |
| 8.0 · 26 | [75/75](https://github.com/shresthashim/suna/actions/runs/53134703446) | 11/16 | 325 ms | 471 ms | [JSON](measurements/connected/api26-1.2.json) |
| 9 · 28 | [75/75](https://github.com/shresthashim/suna/actions/runs/53134716032) | 13/16 | 445 ms | 409 ms | [JSON](measurements/connected/api28-1.2.json) |
| 10 · 29 | [75/75](https://github.com/shresthashim/suna/actions/runs/53134712755) | 13/16 | 540 ms | 885 ms | [JSON](measurements/connected/api29-1.2.json) |
| 14 · 34 | [75/75](https://github.com/shresthashim/suna/actions/runs/53134700122) | 13/16 | 503 ms | 1,225 ms | [JSON](measurements/connected/api34-1.2.json) |
| 17 · 37 | [75/75](https://github.com/shresthashim/suna/actions/runs/53134719424) | 13/16 | 472 ms | 309 ms | [JSON](measurements/connected/api37-1.2.json) |

The five runs reported no rebuffers or audio underruns when returning from Listen to Watch. The timings are single observations on shared runners. [Decoder coverage](COMPATIBILITY.md#decode-results) depends on the device.

- The [storage tests](../app/src/androidTest/java/com/suna/player/DownloadTest.kt) opened a result and the **⋯** menu, changed the selected format, saved the file and started playback with online music disabled. API 29, 34 and 37 also repeated the three synthetic saves on a fresh install without audio library access. The Android 8 and 9 tests supplied a document URI at the picker boundary.
- The [Opus round trip](../app/src/androidTest/java/com/suna/player/WebmAudioTest.kt) checked the header, title, artist, final sample position and every encoded packet. The [source tests](../app/src/androidTest/java/com/suna/player/YouTubeRecordingTest.kt) covered the size limit, source identity and a finite AAC playlist. A temporary server failure could retry once before writing. Cancellation, a partial write or rejection could not create a second file.
- The [song menu test](../app/src/androidTest/java/com/suna/player/TrackMenuTest.kt) scrolled to the last action and dismissed the sheet from the handle and the list. Physical-device frame pacing remains unmeasured.

### Source quality and live transfers

A Linux JVM harness called the production Kotlin client with the [Blender Foundation’s](https://peach.blender.org/about/) [Big Buck Bunny](https://www.youtube.com/watch?v=aqz-KE-bpKQ) and [trailer](https://www.youtube.com/watch?v=GJVwbyAY4Sk). The harness used Android compatibility stubs for Media3. FFmpeg decoded the output independently. The repository contains only synthetic test audio.

| Test | Observed result |
| --- | --- |
| Full recording | Offered 128,668 bps Opus and 129,481 bps AAC. The selected 10,206,682-byte WebM became a 10,061,508-byte Ogg Opus file. All 31,730 packet hashes and the decoded stereo PCM matched. |
| Trailer | A direct M4A kept all 535,702 bytes. A separate run using only the supplied HLS playlist saved 529,936 bytes of complete AAC frames. Both decoded as stereo AAC at 44.1 kHz. |
| Independent retry | An initial Opus request returned HTTP 403 without a save. A later independent request completed. No temporary addresses or media are published. |
| YouTube Music on Android 14 | The [hosted emulator](https://github.com/shresthashim/suna/actions/runs/53135680156) received a sign-in request before the transfer. The live YouTube download still needs a phone check. The five offline suites above use synthetic responses. |
| Audius on Android 14 | The [live transfer](https://github.com/shresthashim/suna/actions/runs/53134709658) saved the [CC0 recording](#public-audius-transfer-on-android-14) on a fresh install, matched the 9,216,078-byte WAV and played it locally. |

## Suna 1.1.0 on GitHub

[Stable APK](https://github.com/shresthashim/suna/releases/download/v1.1.0/suna.apk) · [Source `0549832`](https://github.com/shresthashim/suna/commit/054983226d31ef4599e1ee8b29ef347aff2661cb) · [Release notes](https://github.com/shresthashim/suna/releases/tag/v1.1.0)

The signed `com.suna.player` APK is version 1.1.0, code 5, **3,566,045 bytes**. We rebuilt the merged revision with the Android SDK and signed outside Gradle. The [GitHub verifier](../tools/verify_github.py) checked the version, source, manifest, alignment, signing history and expected signer for each API from 26 through 37. Each ZIP entry matched the unsigned release.

```text
6945355fb8e9529bac3b252290338bf721a2fa21bdd716307644a3ac43e923dd  suna.apk
```

The [release build checks](https://github.com/shresthashim/suna/actions/runs/53119113270) covered 27 Kotlin core tests, 124 app JVM tests, 41 repository tests, lint, package inspection and the download page. The local build also assembled the benchmark APKs and checked the [new profiles](PERFORMANCE.md#suna-110-playback-profiles). Debug and release lint each reported one shortcut usage hint, zero warnings and zero errors. The four database schemas and the app manifest match 1.0.0.

### Android playback and upgrades

Each row links to two independent runs on disposable x86_64 emulators. The debug tests used the release branch. The [upgrade runner](https://github.com/shresthashim/suna/pull/68) verified the signed revision, the unchanged build inputs and the APK digest before boot. It installed the public 1.0.0 APK, skipped onboarding, created a playlist, installed the signed 1.1.0 APK in place and reopened the playlist. Android kept the app UID and Suna did not repeat onboarding.

| Android · API | App tests | Signed update | Audio samples | First frame | 2,000 entries | Data |
| --- | ---: | --- | ---: | ---: | ---: | --- |
| 8.0 · 26 | [64/64](https://github.com/shresthashim/suna/actions/runs/53119123448) | [Passed](https://github.com/shresthashim/suna/actions/runs/53122186264) | 11/16 | 273 ms | 649 ms | [JSON](measurements/connected/api26-1.1.json) |
| 9 · 28 | [64/64](https://github.com/shresthashim/suna/actions/runs/53119116517) | [Passed](https://github.com/shresthashim/suna/actions/runs/53122182668) | 13/16 | 564 ms | 335 ms | [JSON](measurements/connected/api28-1.1.json) |
| 10 · 29 | [64/64](https://github.com/shresthashim/suna/actions/runs/53119130561) | [Passed](https://github.com/shresthashim/suna/actions/runs/53122189652) | 13/16 | 245 ms | 868 ms | [JSON](measurements/connected/api29-1.1.json) |
| 14 · 34 | [64/64](https://github.com/shresthashim/suna/actions/runs/53119126894) | [Passed](https://github.com/shresthashim/suna/actions/runs/53122192980) | 13/16 | 432 ms | 1,204 ms | [JSON](measurements/connected/api34-1.1.json) |
| 17 · 37 | [64/64](https://github.com/shresthashim/suna/actions/runs/53119119988) | [Passed](https://github.com/shresthashim/suna/actions/runs/53122179337) | 13/16 | 491 ms | 386 ms | [JSON](measurements/connected/api37-1.1.json) |

The tests returned to Watch from Listen with zero rebuffers and zero audio underruns. The timings are single observations on shared runners. The [decoder checks](COMPATIBILITY.md#decode-results) record format outcomes separately. Apple Lossless, MPEG program stream and WMA did not produce audio on these images. Neither FLAC sample played on API 26.

The Android 9 run exercises a [listener cleanup fix](https://github.com/shresthashim/suna/commit/ca180e6105f6f37c8898ec7f4cf1fe6b83eaf28e). It cancels a video observer from the instrumentation thread, leaves listener removal on the player looper and checks visible picture pixels in the player and fullscreen. The Android 17 runner verifies its AVD target before boot. All five runs used 4 KiB app pages.

On Android 10 and later a separate fresh-install step saved and played a silent WAV with audio library access denied. The [release branch transfer](https://github.com/shresthashim/suna/actions/runs/53119114497) also passed the [live Audius check](#public-audius-transfer-on-android-14) with an independent CC0 recording. These are emulator results. The [Realme phone report](#preview-1-user-feedback) concerns an earlier build.

The document save test compared every byte of the 24-bit, 96 kHz mono FLAC fixture with the file on disk. On Android 9, 10, 14 and 17 the test also confirmed that Suna reported the original format, sample rate, bit depth and channel count. On Android 8.0 the byte check runs even if the platform cannot inspect FLAC.

### Mobile downloads for Suna 1.1.0

Signed-out mobile Chromium at 393 × 852 opened all four APK links on the [repository page](https://github.com/shresthashim/suna) and both APK buttons on the [website](https://shresthashim.github.io/suna/). Each tap downloaded `suna.apk` with the exact signed bytes. The latest and versioned links returned matching APK and checksum files. Both public QR images decoded to the [latest release](https://github.com/shresthashim/suna/releases/latest).

The [site checks](WEBSITE.md) covered 14 viewport sizes in Chromium, Firefox and WebKit. They exercise phone edges, download links, the offline feature preview, keyboard controls and playback. These checks use browser emulation.

## Online search and device downloads

On 1 January 2027 the [search change](https://github.com/shresthashim/suna/pull/63) passed 59 tests on both [API 26](https://github.com/shresthashim/suna/actions/runs/53093793255) and [API 34](https://github.com/shresthashim/suna/actions/runs/53093789998). A counting test catalog saw two requests for Songs → Albums → Songs, then one for Refresh. Switching services by itself sent no query. Clearing the search forced a new request.

The [download change](https://github.com/shresthashim/suna/pull/64) passed 63 tests on [Android 8.0](https://github.com/shresthashim/suna/actions/runs/53095180174) and [Android 14](https://github.com/shresthashim/suna/actions/runs/53095176942). A separate Android 14 fresh install saved a silent WAV before any test granted audio permission. The test read back all 768,044 bytes, inspected the [saved-file dialog](screenshots/download-saved.png), switched online music off and played the local URI through the app’s Media3 session. Repeated saves used distinct filenames. An interrupted transfer left no pending row. The document path used a private test provider and preserved a nonempty destination.

These checks used a simulated catalog. A separate public metadata and HTTP header check found both audio-specific and generic binary responses on Audius. No live music file was needed for the regression tests.

### Public Audius transfer on Android 14

On 1 January 2027 two live searches of the Audius download catalog returned the same public recording as the only result. One used `48kHz CC0 Stem QA`. The other combined the full title and artist using the [1.1.0 search logic](https://github.com/shresthashim/suna/blob/v1.1.0/app/src/main/java/com/suna/player/online/Routes.kt#L25-L30). Both responses marked it available for public download. These queries ran from the development host. The Android transfer used the fixed track ID to stay independent of search ranking.

The [separate online check](https://github.com/shresthashim/suna/actions/runs/53114043338) ran on a fresh Android 14 x86_64 emulator without audio library access. It used the production download code in a debug app. The source was a [CC0 test recording from VocalRemover.one Audio Lab](https://audius.co/vocalremoverone/120-bpm-full-vs-drums-only-vs-drumless-48khz-cc0-stem-qa). The test requests that specific file by ID. The search and menu checks above use a controlled catalog.

Suna saved **9,216,078 bytes** through MediaStore. With online music turned off, the test read the device copy, verified its digest against an independent download of the original and started playback from the local URI. Suna and `ffprobe` agreed on **16-bit PCM, 48 kHz, stereo**. The reference was 48 seconds long. The test deleted its own recording after playback began.

| File | SHA-256 |
| --- | --- |
| Source WAV and Android copy | `22b9a49942b74ad117f8579bfcf5a89dea9d101e8094fc9633c0e44ae43fe085` |

[Run the check](../tools/README.md#verify-a-public-download) separately from the offline suite. A successful transfer covers that recording at the time of the run. It cannot establish availability or quality for other artists.

## Optimized builds and profiles

On 1 January 2027, [verification of the profile refresh](https://github.com/shresthashim/suna/actions/runs/53086114116) passed 108 JVM tests, 36 tooling tests, debug and release lint, and the download page checks in Chrome. The runner built the debug APKs, the benchmark drivers and the unsigned release APK and App Bundle. The Room schemas and all 146 release dependency coordinates matched the repository. The published 1.0.0 APK is unchanged.

The original runner lacked `profgen print`. The collector now checks Android SDK Command-line Tools 20.0 before starting an emulator. [The Android 14 capture](https://github.com/shresthashim/suna/actions/runs/53014934026) matched every [refreshed rule](PERFORMANCE.md#profile-refresh--1-january-2027) against the unminified APK.

A separate local build ran `:app:assembleBenchmark :benchmark:assembleBenchmark`. The optimized app used `com.suna.player.benchmark` with debugging disabled. Both `baseline.prof` and `baseline.profm` were present and nonempty in the APK. Android’s `profgen dumpProfile --strict` decoded the compiled profile successfully.

## Read-only playback and library state

On 31 December 2026, [the state ownership change](https://github.com/shresthashim/suna/pull/58) passed all 54 instrumentation tests on each of two fresh AOSP x86_64 emulators. The [new privacy test](../app/src/androidTest/java/com/suna/player/OnlineTest.kt) supplied a synthetic lyrics response, switched online music off, verified that the result disappeared and tried to deliver it again. It did not call a live provider.

| Android | Run | Return to Watch | Start in a 2,000-entry queue | Results |
| --- | --- | ---: | ---: | --- |
| 8.0 · API 26 | [54/54](https://github.com/shresthashim/suna/actions/runs/53012806716) | 284 ms | 417 ms | [JSON](measurements/connected/api26-state.json) |
| 14 · API 34 | [54/54](https://github.com/shresthashim/suna/actions/runs/53012830266) | 402 ms | 1,317 ms | [JSON](measurements/connected/api34-state.json) |

The emulator configuration matched the [core checks](#kotlin-core-and-android-regression-checks) below. The 16 decoder samples produced the same audio, picture and PCM results as the original run on each API. Neither Watch check logged a rebuffer or an audio underrun. Each timing is one observation. The [physical hardware checks](RELEASE.md#on-device-checks) remain separate.

On the compiled debug app, `javap` showed nine read-only `StateFlow` getters and one `SharedFlow` for the ten changed streams. The playback clock still checks the private flow’s subscriber count. JDK 21’s `jdeps` resolved the core JAR against `java.base` and the Kotlin standard library alone.

The [first hosted project verification](https://github.com/shresthashim/suna/actions/runs/53012021331) passed on `main` before this change. It covered 108 JVM tests, 31 tooling tests, Android lint, debug and unsigned release packages, the benchmark drivers, schema and inventory checks, and the download page in Chrome.

## Kotlin core and Android regression checks

On 31 December 2026, [the refactor](https://github.com/shresthashim/suna/pull/55) split pure Kotlin processing, library state and playback timing from the code that talks to Android. These checks cover source changes after the published 1.0.0 APK.

| AOSP emulator | Before | After | After-run data |
| --- | --- | --- | --- |
| Android 8.0 · API 26 | [53/53](https://github.com/shresthashim/suna/actions/runs/53009239039) | [53/53](https://github.com/shresthashim/suna/actions/runs/53010190968) | [JSON](measurements/connected/api26-core.json) |
| Android 14 · API 34 | [53/53](https://github.com/shresthashim/suna/actions/runs/53008998361) | [53/53](https://github.com/shresthashim/suna/actions/runs/53010185354) | [JSON](measurements/connected/api34-core.json) |

The four hosted runs used fresh x86_64 images with 4 KiB pages, 3,072 MiB RAM, two virtual CPUs and a 576 × 1216 display at 240 dpi. The [first setup attempt](https://github.com/shresthashim/suna/actions/runs/53007797458) stopped before instrumentation. [Sharing the emulator directory](https://github.com/shresthashim/suna/pull/54) fixed startup. The subsequent runs used the same 53 tests and the same validation rules.

For each API, audio, video and PCM outcomes matched across all 16 decoder samples. The Watch check reported zero rebuffers and zero underruns. Both WAV and MP3 transition tests mixed audio. Timing observations on separate hosts do not establish a speed change.

**Local checks.** All 101 original JVM test methods passed alongside seven new listening and fade tests. The total was 19 in `:core` and 89 in `:app`. A clean source archive ran `:core:test` with JDK 21, cached dependencies, no Gradle build cache, no `local.properties` and no Android SDK environment variables.

`verifyDebug`, `:benchmark:assemble` and `verifyRelease` passed. Debug and release lint each reported zero errors, zero warnings and one existing hint about launcher shortcut usage. The package verifier checked the debug APK, unsigned release APK and unsigned bundle with bundletool 1.18.3. All four exported Room schemas and the 146-entry dependency inventory stayed unchanged.

These checks did not use a physical phone, measure battery consumption or stream from live providers. The [device coverage gaps](KNOWN_ISSUES.md) remain open.

## Android download page

On 31 December 2026, [GitHub Pages deployed](https://github.com/shresthashim/suna/actions/runs/53005249381) the contents of `site/` from [PR #51](https://github.com/shresthashim/suna/pull/51). All 27 files served over HTTPS matched the merged files. The repository homepage points to [the live site](https://shresthashim.github.io/suna/).

- The [browser checks](WEBSITE.md#check-a-change) passed on the live site in Chromium 161, Firefox 162 and WebKit 27.2. They checked both outer phone edges at 14 viewport sizes between 320 and 1920 pixels, feature selection, widget previews, video playback, FAQs and basic navigation without JavaScript.
- In a signed-out Chromium session with a 360 × 800 Android viewport and touch input, both APK buttons downloaded `suna.apk`. Both files matched the 3,549,661-byte [signed release](#suna-100-on-github) byte for byte. The desktop QR decoded to the latest release URL, which opened `v1.0.0`.
- A local axe-core pass on the main page, video dialog and expanded questions found no violations in the selected WCAG A and AA rules in those browsers. These checks used browser emulation. TalkBack and installation on physical phones need separate tests.

## Suna 1.0.0 on GitHub

[Release v1.0.0](https://github.com/shresthashim/suna/releases/tag/v1.0.0) was built from [`a5819df`](https://github.com/shresthashim/suna/commit/a5819df7977e15b37717bc7aa3ea8c05b79bb0ae). Code 4, package `com.suna.player`, minimum API 26, target API 37. The optimized APK is 3,549,661 bytes. [Latest APK](https://github.com/shresthashim/suna/releases/latest/download/suna.apk) · [Latest SHA-256](https://github.com/shresthashim/suna/releases/latest/download/SHA256SUMS)

```text
eb9bb9735f185fa6039e0cec36300b49d74943051ebfd97a7a407f2a0317cfb0  suna.apk
```

### Build and test results

- All 101 JVM tests, 25 Python tooling tests and 53 Android tests passed. AndroidJUnitRunner completed in 101.932 seconds on an Android 14 x86_64 emulator with 4 KiB pages. The regression tests check that queue confirmations leave the mini-player tappable and that the GitHub link opens on demand without enabling streaming.
- The [Android measurements](measurements/connected/api34-1.0-final.json) come from the debug test suite. Watch returned in 541 ms with zero rebuffers and zero underruns. The 2,000-item queue test took 930 ms.
- Debug and release lint each reported zero errors and warnings, with one launcher shortcut ranking hint. The debug APK, optimized APK and unsigned bundle passed the [artifact checks](../tools/verify_artifacts.py). Regenerating the dependency inventory produced the same 146 entries.
- The [GitHub verifier](../tools/verify_github.py) checked the signed package, version, source revision, 16 KiB alignment, certificate fingerprints and signing history. Android’s SDK tools accepted the expected signature separately for every API from 26 through 37. These are signature checks. The table below lists the devices that ran the signed app.

### In-place updates

These tests used AOSP x86_64 emulators and the existing GitHub preview APKs. Each device had **Amber Light** saved as a favorite, added to the **Sunrise** playlist and paused in an 11-item queue. Installing the signed APK over the existing app preserved the app UID, first install time, queue, favorite and playlist. The installed APK pulled from each emulator matched the signed file byte for byte.

| Android | Previous version | Signer accepted | Paused before → restored | Widget bindings |
| --- | --- | --- | --- | --- |
| 8.0 · API 26 | 0.1.0 Preview 1 | Original, v2 | 3,836 → 3,836 ms | Untested |
| 9 · API 28 | 0.2.0 Preview 1 | Successor, v3 | 21,221 → 21,325 ms | All six retained |
| 14 · API 34 | 0.2.0 Preview 1 | Successor, v3 | 4,696 → 4,839 ms | All six retained |

On Android 8.0, local playback resumed and the online chart later loaded 100 songs. Its first recording played for 13 seconds. On Android 9 and 14 a separate test host retained each widget ID and provider pair. Play from Minimal and pause from Vinyl both worked after key rotation. Android recorded no Suna crash or ANR during the update checks.

### Listening checks on Android 14

- **Local playback and widgets.** Two play and pause cycles using Android media keys worked with the display asleep. All six [widget bindings](GALLERY.md#six-home-screen-widgets) kept their original IDs. The Lyrics widget followed the imported LRC. In airplane mode, Quick mix played the restored Sunrise playlist. Minimal resumed it and Vinyl paused it.
- **Video.** Switched *Sajha (Live Session)* to Listen. Android’s media volume changed from 5 to 6 and back to 5 with the volume keys. Audio advanced with the screen off. Pausing left the session at 10,549 ms and returning to Watch showed the picture at 10,718 ms.
- **Streaming.** The app’s network statistics had no byte entries while entering a query. After submission, “Dhairya” by Sajjan Raj Vaidya played through YouTube Music. Screen-off playback advanced from 18,657 to 81,801 ms. After a seek to 318,652 ms, **Try Audius** found another recording. **Play next** left the mini-player usable during the confirmation. The queue moved to Audius automatically.
- **Privacy and resume.** After a force-stop, the same two tracks returned paused at 5,038 ms on the Audius recording. The app’s byte counters stayed unchanged through launch. In airplane mode the YouTube favorite showed its title and artist. Turning off online music emptied the stream queue.
- **Fresh install.** Chose **Skip for now** without granting music or video access. No app traffic appeared in Android’s counters through the online welcome screen. Enabled online music, opened the YouTube Music global chart, loaded all 100 entries and played the first recording. Android still showed all media permissions denied.
- **Download.** Saved an artist-enabled Audius WAV through Android’s file picker. MediaStore reported 5,795,844 bytes and 32,856 ms. Turned off online music and enabled airplane mode. Granted only audio access, opened the local copy in Library and paused it at 6,288 ms.

The online checks used live services. The same YouTube song requested sign-in during an earlier run. [Playback options](ONLINE.md#when-playback-is-unavailable) describe how to switch services. The [Realme 9 Pro+ report](#preview-1-user-feedback) applies to the first preview. Physical device checks for 1.0.0 are still open.

### Mobile downloads for Suna 1.0.0

Checked the public [README at publication](https://github.com/shresthashim/suna/tree/109e444e8a16ad43dad45cb5d087976cf8d5660a#readme) in signed-out Chromium with touch input. The layout was readable at widths of 320, 360, 393 and 412 CSS pixels. These tests cover the browser download. The installation checks above used Android emulators.

| Path | Result |
| --- | --- |
| README | Tapped the orange button at 360 pixels and the text link at 393 pixels. Both returned the signed APK. The QR panel and installation step also downloaded that file. Both checksum links returned the same 75-byte file. |
| QR | Decoded the visible QR code from the 360-pixel browser screenshot. Its link opened the latest stable release. The three QR images published in the repository also decoded at 630, 196, 154 and 128 pixels. |
| Release pages | Tapped the APK and checksum on the 1.0.0 release. Both older releases’ update banners delivered 1.0.0 and their archived assets kept the original digests. |
| Redirects | The latest links followed two HTTPS redirects and version-specific links followed one. All returned HTTP 200. The downloaded APK passed the same signature, checksum and source checks as the local build. |

## Two online catalogs on Android 14

On 31 December 2026 the feature build passed all 101 JVM tests and [52 device tests](measurements/connected/api34-1.0.json) on Android 14, API 34, x86_64, 4 KiB pages, at 576 × 1216. This was a temporary AOSP emulator. Gradle and the emulator ran separately. The device run took 111.338 seconds. Parsing the runner output and log again produced identical measurements. No crash or ANR appeared in that run. The suite covers migrations from schemas 1, 2 and 3 to 4, provider boundaries, disabled-network behavior, title expiry, playlists, local codecs and queue controls. Real provider calls were separate manual checks.

- **Search and playlists.** Skipped device access and enabled online music. Suna’s UID byte counters stayed unchanged while typing. Submitted a search, loaded another page, opened a short public link, an artist, a four-song album and a 100-entry chart. Saved the album without changing the playing queue. A radio request returned 24 related tracks.
- **Playback.** The initial build played “Dhairya” by Sajjan Raj Vaidya in Media3. After seeking near the end, two play and pause cycles with the display asleep advanced the clock from 315,532 to 318,601 to 321,669 ms. Added an Audius song next and observed the session change sources automatically. A cold launch kept the restored queue paused. Refresh loaded six titles.
- **Choosing a different recording.** When YouTube requested sign-in, the updated build stopped playback and offered an external link and **Try Audius**. The latter found an Audius recording for the same title and artist. It played in the original session. The test did not treat the two recordings as identical.
- **Storage and privacy.** Search alone left both the local media table and saved title table empty. Playing and favoriting one YouTube song produced one saved label. After a force-stop and airplane-mode restart the favorite showed its title and artist. The Audius item stayed paused at 14,117 ms. Switching online music off cleared the title table and active stream queue while retaining the favorite ID.

These checks used development APKs. For the published binary see the separate release evidence. The Realme report below concerns the first preview.

## Installable preview

Suna 0.2.0 Preview 1 combines optional online listening and the six widget styles. The published files were the preview APK and its checksum. Both anonymous GitHub downloads followed HTTPS redirects. The downloaded APK matched the local file byte for byte and passed signature verification.

| Package check | Result |
| --- | --- |
| Source | [`6f4fcd9`](https://github.com/shresthashim/suna/commit/6f4fcd9e313a11c962438664c2e1231e50440171) · `v0.2.0-preview.1` · version code 3 |
| Android | `com.suna.player` · minimum API 26 · target API 37 · ARM and x86, 32-bit and 64-bit |
| Size | 3,468,481 bytes · one installable APK |
| Build | R8 optimized, resources shrunk and debugging disabled. Same development certificate as the 0.1.0 preview. |
| APK SHA-256 | `cf32b0d31a5da4229feb887068a6f369cd3074a3004282fdc185d501484cffe8` |
| Certificate SHA-256 | `efe479887e6d78720352d4563184fed9a4676dab50f5d9f2428c12908c6b99d2` |
| Access | Internet permission for optional features. Media permissions and selected folders remain separate. No microphone or broad file management permission. |

**Mobile download.** Checked the live GitHub README in a signed-out Chromium session with touch input. Tapping the orange button at 360 CSS pixels and the text link at 393 pixels downloaded the same APK. The QR code opened the versioned release at 588, 196 and 154 pixels. The old release page links to the update and keeps both original assets.

**Build checks.** Debug, preview and release lint each reported zero errors, zero warnings and one suggestion about reporting launcher shortcut use. The first unsigned build stopped during lint. A separate run completed successfully. The [artifact checks](../tools/verify_artifacts.py) passed for the debug APK, preview APK, unsigned release APK and unsigned App Bundle. Bundletool 1.18.3 validated the bundle. All 145 release coordinates matched the [dependency inventory](dependencies.csv). Only the installable preview and its checksum were uploaded.

**Update on Android 12.** Installed the previous GitHub APK on a fresh x86_64 AOSP emulator and updated in place with the new preview in airplane mode. The existing media permission, favorite, three timed lyric lines and paused 11-item queue survived. The player reported 1,897 ms before the update and 1,904 ms after it. Android kept the two existing widget IDs and their hosts. The old launcher pin showed the song and artwork as Minimal.

Pinned the remaining five designs from Suna. Android reported six bindings in Launcher3 and six in a separate test host. Minimal started the local track and AMOLED paused the same session at 3,667 ms. The Lyrics widget showed the imported line and Artwork showed the favorite.

**Live playback after updating.** With connectivity restored, Android reported no traffic for the app UID before online music was enabled. After enabling it, a search returned a 3:34 Audius track that played in the optimized APK. With the display asleep, two pairs of play and pause events sent through Android’s `AudioManager` moved the position from 7,429 to 10,740 to 13,793 ms. The event log showed no app crash or ANR. The [earlier Android 12 focus timeout](#optional-online-music-on-android-12) remains a physical-device test case.

### Android 14 verification

On 31 December 2026, a fresh Android 14 x86_64 AOSP emulator (API 34, 576 × 1216 at 240 dpi, 4 KB pages) ran the same debug and instrumentation APKs as Android 12 in airplane mode. All [45 tests](measurements/connected/api34-0.2.json) passed in 97.985 s. A second extraction from the logs produced an identical report. No crash or ANR appeared in the run.

After removing the two test packages, installed the signed-out GitHub download and chose **Skip for now**. Both music and video read permissions stayed denied. A public Audius track played after opt-in. With the display asleep, two play and pause cycles sent through Android’s audio service advanced the position from 9,330 to 12,321 to 15,385 ms. A test host bound all six widgets. Vinyl resumed the stream and Artwork paused the same session at 17,959 ms. The event log showed no crash or ANR during the playback check.

The [realme 9 Pro+ report](#preview-1-user-feedback) concerns 0.1.0. The Android 14 work above used an emulator.

## Discovery and day replay

The [Android 12 debug run](measurements/connected/api31-0.2.json) used app sources through [59e4e34](https://github.com/shresthashim/suna/commit/59e4e34515dfade6e59933c6f1dc166508d6335d) on a fresh Android 12 AOSP emulator in airplane mode. AndroidJUnitRunner reported 45 passes in 94.983 s. The report tool checked all expected methods and Android logs twice before clearing device data. No crash or ANR appeared during this run. The earlier locked-screen observation in the [online checks](#optional-online-music-on-android-12) remains open.

| Check | Result |
| --- | --- |
| JVM and tools | 91 JVM tests with zero skips or failures. 20 Python verification tests passed. |
| Android lint | Zero errors and warnings. One suggestion to report launcher shortcut usage. |
| Local decoding | 13 of 16 test files produced output. Watch returned in 605 ms with no rebuffers or audio underruns. The 2,000-entry case took 858 ms. |
| Debug APK SHA-256 | `019a3bead1ced155a57a7b7cc78ff28264fbb285d95165758ddd8d2e485db304` |
| Android test APK SHA-256 | `1f2b9546a095c3d621ef5df679547cc55b7476c4de86aa054c605fa1da13c3c8` |

Manual checks used a disposable Android 12 AOSP x86_64 phone at 576 × 1216, 240 dpi, in airplane mode. The library had twelve synthetic recordings, including two files named `Amber Light.mp3` in different folders. These tests used debug builds from the discovery branch.

| Journey | Observed |
| --- | --- |
| Import M3U8 | Two ready, one ambiguous, one missing, one duplicate, one external link. Choosing the intended file saved three unique local entries in file order. |
| Import CSV | Title and artist matched three recordings, including साँझ by आरव. The absent fourth entry stayed out of the playlist. |
| Edit playlist | An early run showed a clipped suggestion after asynchronous loading. Publishing the rows together showed the heading and the full first suggestion immediately. Selecting and adding a recording updated the playlist. |
| Song radio | Previewed a local mix, skipped and restored a suggestion, then started playback. The revised ranking offered four recordings related by performer and genre without filling the queue with unrelated neighbors in the same folder. |
| Other versions | Replaced Amber Light with its acoustic copy. Android reported 31,625 ms, paused, with 12 queue entries before and after. A separate test used the same song in three shuffle positions, changed only the middle entry, and verified play from zero when the duration metadata differed by ten seconds. |
| Day replay | With history on and replay off, 16 seconds went to the day's total and zero DayTrack rows were written. After enabling replay, two recordings added 14 and 6 seconds. The total became 36 seconds. **Play this day** rebuilt a two-item queue. |
| Calendar and Home | After the timing checks, synthetic daily records and an older favorite exercised month and year selection and Forgotten favorites. This data was for display checks only. |
| Lyrics and video | Loaded a three-line LRC file, sought back to the start and saw the first two lines. In landscape, a playing local MP4 appeared beside the highlighted lyric on the same screen. |

After a layout change, an additional switch to the local acoustic copy kept the paused playhead at 30,817 ms in a 12-entry queue. At both normal and 160% text size the two-line title, timed lyric preview and device and speed controls were accessible. See [the captures](GALLERY.md#search-rediscover-and-replay).

## Optional online music on Android 12

These checks used a disposable Android 12 AOSP x86_64 emulator at 576 × 1216, 240 dpi. All content came from synthetic test media or explicit public requests. No personal library or account was used. Live results vary by date and region.

| Check | Observed |
| --- | --- |
| No storage access | Skipped onboarding permissions. The user ID’s Android network counters were unchanged from before opt-in through typing an online query. A submitted query produced results and full playback. |
| Player | Marked a favorite and sought near the middle of a 3:34 track. Playback progressed with the display asleep. Android audio controls paused, resumed and paused again. |
| Airplane mode | An online chart request offered a retry. The privacy switch stopped streams and left the named playlist’s five members intact. |
| Discovery | A live playlist offered 5 of 6 songs. Saving it produced 5 ordered references. Song radio preview kept the queue unchanged. Play all queued 24 items. |
| Process restart | The paused 24-song queue returned at 2,997 ms with no change in Android’s traffic counters. Play resolved the title, and the system session advanced past 8 seconds. |
| Lyrics | A live LRCLIB lookup matched the streaming recording. A line tap advanced Android’s reported playback position from 14,419 ms to 34,413 ms. |
| Storage | A subsequent in-app favorite and online queue check showed zero provider rows in the local Media table. The references come directly from user-owned selections. |
| Cancellation | The first implementation truncated partial data and left an empty document. After the fix, canceling a new transfer at 393,216 bytes left no download or MediaStore entry on this image. |
| Alternate stream | A live public query found two other uploads matching the playing recording. Switched one queue slot while paused. Android reported 25,519 ms before and 25,716 ms after. Playback resumed and reached 35,734 ms. |
| Share | Android opened its share sheet with just a public Audius page. Dismissed the chooser without selecting a recipient. |
| External search | Android launched an HTTPS YouTube Music search in its browser activity. Playback inside that other app was outside the test. |
| Original file | An artist-enabled 32-second sample passed the download filter. Android’s picker saved a WAV of 5,795,844 bytes. MediaStore measured 32,856 ms. After granting music access it played locally with airplane mode enabled and online music off. |

The test image rejected a package-less media shell command. During a subsequent locked-screen key injection, Android logged focus timeouts involving both Suna and Quickstep. A captured Suna main-thread stack was idle in the message loop. A second pass using a small test host and `AudioManager.dispatchMediaKeyEvent` succeeded. The first timeout remains unexplained. Verify lock-screen media buttons, Bluetooth, interruptions and long streams on a physical phone. Results here do not establish behavior on every launcher, network or device.

## Home screen widgets on Android 12

The gallery and controls were exercised on an isolated Android 12 (API 31, x86_64) AOSP emulator with Quickstep. No personal media or Google account was used. The first display was 720 × 1512 at 300 dpi. The smaller repeat runs used 576 × 1216 at 240 dpi with airplane mode on.

- The [launcher tests](../app/src/androidTest/java/com/suna/player/LauncherTest.kt) checked six private providers, disabled periodic updates, both empty and populated layouts, cover replacement, favorite state and controls at 100% and 200% font scale. The [local tests](../app/src/test/java/com/suna/player/WidgetTest.kt) covered stable Daily mix selection, unavailable entries, favorites and lyric timing.
- The first suite completed 35 of 36 cases. Video navigation reported a Media3 listener disposal on the instrumentation thread. A separate run showed the emulator’s System UI error dialog over the video. A later attempt timed out on a focus change. The interrupted run left a duplicate fixture, which was removed after matching its digest. With the smaller display and the Android fullscreen prompt acknowledged, the navigation path passed alone and as part of a complete 36-test run. The Watch transition in that run took 551 ms, with zero rebuffers or audio underruns.
- A separate test host bound all six real providers at once. Tapping the record resumed the same paused item, the AMOLED strip paused it, and Artwork changed its favorite state. Skipping from Minimal changed the title on all players. Quick mix started the eleven-item Daily mix and then the one-item Favorites collection. Static placement did not start playback.
- Lyrics opened the correct recording and imported a three-line LRC file. The first background run kept displaying the first line. The player now publishes the existing background clock while a listener needs it. A fresh service start from Quick mix then showed the expected lines at the start, around six seconds and around nine seconds without opening the activity. The [service test](../app/src/androidTest/java/com/suna/player/EngineTest.kt) also checks background clock advancement.
- Quickstep presented the system pin dialog for each style from Settings. Pinning Artwork left the current item paused. Physical OEM launchers, power use and Bluetooth output still need device checks.

## GitHub Preview 1

On 29 December 2026 the 0.1.0 GitHub preview shipped one installable APK and its checksum. The embedded source revision matches the Git tag. A signed-out download returned HTTP 200 and matched the locally verified APK byte for byte.

| Property | Verified value |
| --- | --- |
| [Source](https://github.com/shresthashim/suna/commit/9f56d543356eab4ebd959fbd606fbb042ac1201e) | `v0.1.0-preview.1` · `9f56d54` |
| Package | `com.suna.player` · version code 2 |
| Minimum and target | Android 8.0 (API 26) and API 37 |
| Size | 3,334,518 bytes |
| APK SHA-256 | `baa8cf3f80600fc98db8a9b31a270ee579884259011e2cf089c7eac9e343c231` |
| Development certificate SHA-256 | `efe479887e6d78720352d4563184fed9a4676dab50f5d9f2428c12908c6b99d2` |

- Built with R8 optimization and resource shrinking. Checked a single APK with no split requirements or test-only flag. Debugging is disabled. Verified its v2 signature and compared the certificate with the previous local debug APK. No production signing key was used.
- Checked launcher and widget entries, the private playback service, the media permission list, 16 KB ZIP and ELF alignment, bundled ART profiles and the license texts. Both native libraries cover `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`. The 145 preview dependencies matched the [inventory](dependencies.csv).
- All 62 JVM tests and 14 Python checks passed. Preview lint reported zero errors, a redundant icon directory qualifier and a shortcut usage hint. Debug lint also reported two tool update warnings.
- The revised instrumentation APK compiled. The [earlier emulator results](#decoder-recovery-regression-runs) used a different APK. The Android 11 workaround limits the queue exposed to the platform controller on that version.

### Preview 1 user feedback

On 29 December 2026, one user reported that Suna worked on a **realme 9 Pro+ running Android 14**. This was an overall assessment. The report did not identify which features were tested. The [on-device checklist](RELEASE.md#on-device-checks) remains open, including upgrade, screen-off playback and Bluetooth checks.

### Local production artifacts

Built the unsigned APK and Android App Bundle from the same application sources. Release lint reported zero errors, three warnings and one hint. [The artifact verifier](../tools/verify_artifacts.py) checked debug, preview, release APK and release bundle together. Only the GitHub preview and its checksum are public download assets.

- The release APK was 3,322,218 bytes. The unsigned AAB was 7,384,211 bytes. Both included baseline profiles.
- Google bundletool 1.18.3 validated the bundle and reported `PAGE_ALIGNMENT_16K`. R8 identified one startup DEX out of two. All eight native library files matched the preview. A physical 16 KB ARM device remains on the [release checklist](RELEASE.md).
- The profile and benchmark test targets compiled. Six additional Python tests checked the [benchmark exporter](../tools/benchmark_report.py), for 20 passing tool tests. Feeding the earlier Android 15 measurements through the exporter retained all 387 frame samples and excluded the added test identifiers. No new device timings were collected for Preview 1.

## Index and persistence checkpoint

On 28 December 2026 the Android 15 AOSP x86_64 emulator (900 × 1950, 360 dpi) executed four instrumentation tests with zero failures and zero skips. These check SDK-specific permissions, inserting and deleting a real temporary WAV through MediaStore, missing volume state and ordered queue/playlist persistence. Nine JVM tests passed for search, metadata, filtering, shuffle, timing and lyrics.

The first connected run failed because cleanup deleted the same synthetic URI twice. The fixture now tracks its removal and a repeat run passed. The initial SDK 37.0 metadata check was resolved by installing and compiling with 37.1.

## Playback checkpoint

Thirteen JVM and five connected tests passed. The additional JVM tests cover transparent dry audio with and without metering, saturation bounds at boosted levels, stereo controls and embedded lyrics. The new device test added an H.264/AAC/MP4 fixture to MediaStore. It asserted track selection, continued progress in the background, transport via MediaController, automatic transition and timed pause.

The first real decode caught a shared empty buffer that cannot be copied to itself. The processor now ignores empty input. Two subsequent device runs passed. Codec and audio route coverage is limited to this emulator.

## Interface checkpoint

16 JVM and 6 Android 15 connected tests passed with no skips. The Compose test opened the welcome flow, searched an indexed video, entered fullscreen, switched to listening, created a playlist and recreated the activity. It initially exposed a navigation race in which the first nonempty queue could be preceded by a temporary empty state. The fix only exits a player when a previously populated queue becomes empty.

Manual observations on the isolated AOSP emulator include first denial, re-request, nine audio and two video rows, audio playback, seeking, equalizer selection, queue jump, preview, full-screen landscape, PiP, return to preview and audio-only playback. The session progressed from 8031 ms to 23098 ms while Android reported Asleep. An emulator host process exit interrupted a first media-key attempt. Following restart the restored queue was paused. A new asleep run reported PLAYING at 26749 ms, PAUSED at 29157 ms and PLAYING at 29284 ms after Android media commands. The emulator used a virtual silent audio device. These checks verify state, track selection and progression, not perceptual audio quality.

The folder-only path was also tested with a persisted grant to Music and no broad media permissions. The provider reported a playlist as audio. The scanner now rejects playlist extensions and MIME types. A second run confirmed the incorrect row was gone. The three-level permission mapping and playlist regressions bring the JVM total to 18. Six connected tests passed again after making the service private. Debug lint reported zero errors and five warnings covering tool versions, two unused icons and the versioned adaptive launcher folder.

## Gallery review

Inspected the live welcome, empty and populated library, home, grid and list, artist, album, playlist, search, mixed queue, player, lyric viewer, video, equalizer, statistics and settings screens. Compared dark and light modes. Saving the queue created an eleven-item playlist. Choosing a line in Amber Light.lrc moved the active lyric. Importing Trail.m3u8 resolved all three items in order including the video. Reviewed the [gallery](GALLERY.md) and checked its relative links. The later usability pass corrected singular labels in albums and statistics.

## Android launcher

18 JVM and 8 Android 15 tests passed. The launcher tests check the three registered intents, non-polling provider metadata and actual RemoteViews inflation. The playback test uses immutable widget pending intents to play and pause with the activity in the background.

On the emulator launcher, tapping Add player widget and confirming left playback paused. Tested play, next, pause, app process death and a widget-initiated cold resume. A completed video initially resumed at the end. After correction, repeating process death and tapping Play gave PLAYING at 0 ms and visible video at five seconds. At this checkpoint, switching rapidly into fullscreen could show black video during uninterrupted audio. The surface review below covers the correction.

## Surface transitions and captions

The navigation test now samples the synthetic red mountain clip in Android's display buffer as well as checking the controls. It checks the first preview, activity stop and resume, fullscreen, return to preview and a second fullscreen entry. The first wrapper-based test could miss black video. During the change, a listener cleanup on the instrumentation thread and a simulated surface left registered across test cases both produced failures. Direct lifecycle-bound listeners and explicit surface ownership corrected them.

Two consecutive full runs passed all eight emulator tests, with 18 JVM tests passing at this checkpoint. Manually verified preview and fullscreen with a larger 960 × 540 video, normal animations, background return, paused switching, audio-only toggling and an English embedded timed-text track. The controls originally overlapped the caption in landscape. Verified that the corrected subtitle area sits above the seek bar in both orientations. OEM-specific behavior still requires hardware testing.

## Overlap and audio capability

21 JVM and 10 connected tests passed on Android 15 with no skipped device tests. The new JVM cases exercise complementary PCM mixing, seeking, incompatible layouts and transparent output when disabled. With a one-second overlap, two five-second 44.1 kHz sources reached the third track after 9107 ms for WAV and 9118 ms for MP3 in the last run. The audio processor counted 44100 and 44102 mixed frames respectively. Changing to a 48 kHz successor exercised the non-overlap path. These elapsed times are coarse checks of the transition, not acoustic latency measurements.

The emulator reports no spatial audio capability. The instrumented test verifies that Suna reports this state. Actual spatial rendering, the legacy virtualizer and high-resolution output still need suitable hardware.

## Scale tests and packaged artifacts

22 JVM tests and 11 Android instrumentation tests completed with zero failures or skips. These include the [50,000-record search case](../app/src/test/java/com/suna/player/CollectionScaleTest.kt) and [10,000-row in-memory Room test](../app/src/androidTest/java/com/suna/player/LargeLibraryTest.kt). The latter initially returned the integer from a final log statement, which JUnit rejected. Giving the test an explicit Unit return fixed discovery. Repeated the full Android suite with normal system animations using AndroidJUnitRunner directly.

An archive audit caught AndroidX's generic test activity exported in the debug APK. Removed the test-manifest dependency and supplied a private host for the media tests. The first unsigned APK and App Bundle passed integrity, manifest and native alignment checks. Google's bundletool 1.18.3 validated the bundle, and apksigner verified the debug APK. Release lint found zero errors and four warnings. The first release build used the dependency profiles only. The [performance record](PERFORMANCE.md) covers the subsequent profile capture and measurement.

## Engineering review · runtime

All 29 JVM and 15 Android tests passed. Three successive full Android runs completed with zero failures and skips, including one launch through AndroidJUnitRunner with normal animations. The final run added active level meter checks to the same background case.

New cases cover 40 rapid replacements, deliberate repeated URIs, a 2,000-entry queue, A–B repeat, an immediate deadline while paused, end-of-track sleep, damaged bytes, a deleted content URI, canceling automatic recovery with Pause and a video-only MP4 without sound. The first Android search over 10,000 records measured 241, 242 and 235 ms, compared with 511 ms before the change. Typo matching measured 50, 50 and 48 ms. [Initial and follow-up timings](PERFORMANCE.md) are diagnostic measurements.

StrictMode recorded one leaked-closable warning from `android.view.SurfaceControl.finalize` with callsite `InsetsSourceControl` during the normal-animation navigation run. The logged stack contained framework frames only. It did not recur in the next full suite. Keep checking window and video lifetimes on other Android versions. No StrictMode detection was turned off.

## Permissions, document selection and storage recovery

On Android 15 with the synthetic library, full audio and video access yielded 11 items. Played a video, paused it and revoked video access. The next cold start showed 9 audio files with no video mini player. The system's limited access picker granted Cloud Atlas alone. The library then contained 10 files and the Videos tab listed exactly that one video.

With those grants, opened the system document tree picker and ended the Suna process before confirming the folder. Android returned a single result to a new process. The library showed all 11 recordings, 21 source entries when merging was disabled and 11 again after enabling it. Tests also cover selections with the same filename, folder and size on separate volumes. This uses synthetic source identities, so a real removable drive is still a hardware check.

Three Room cases exercise the current and previous forms of version 1 backups, remapping a changed URI, unmatched records, an unmounted volume, Nepali text, bookmarks, listening totals and resume positions. The invalid cases include truncated data, trailing data, a repeated field, an unsupported version and excessive nesting. Each must leave the original user data intact.

## Usability review · controls and screen sizes

The 320 dp layout used a 720 × 1480 display at 360 dpi with 160% and 200% font scales. The review caught a welcome illustration crossing the title, an awkward track title break and missing space for video options. [Compact and wide captures](GALLERY.md#small-screens-and-larger-text) show the changes. The Android queue and accessibility tests passed together at standard and double text size. A horizontal drag once raised an EQ band by 5 dB. It now scrolls the frequencies without changing gain. A separate test exercises the range actions and a deliberate adjustment.

On a 1760 × 1280 tablet at 280 dpi, Home and Library displayed two columns. Returning to phone width kept Northbound playing from 17,969 to 20,914 ms. A tap moved a playing queue entry to second place, a long drag moved it to fifth and edge scrolling moved it to eleventh. The media session still reported the same recording playing at 27,404 ms.

The first contrast checks measured 3.53 to 1 on album metadata, 4.11 on featured credits and 3.04 on video text. After changing the overlays and label colors, the lowest sampled small-text ratio was 5.05 to 1. White video backgrounds gave 5.40 for text and 3.25 for icons. These automated samples and semantic actions do not establish full TalkBack or Switch Access coverage.

## Usability review · playback

A synthetic MP4 has keyframes about 21 seconds apart. The initial nine-second Watch → Listen → Watch recording had 32 nearly black frames out of 194. A first fix still left flashes as rendering stopped or started. With preview disposal synchronized to the replacement artwork, three more runs showed zero such frames out of 177, 188 and 186. The check used FFmpeg signalstats on a 390 × 162 patch at (88, 306) of each 576 × 1248 capture. This particular red fixture has a mean luma above 49 there. A mean below 26 flags a black output. See the [first clean run](screenshots/watch-listen.gif), converted to 12 fps for the README.

A separate test changes mode during playback, counts rebuffer events and Media3 audio underruns and checks real display pixels after the first rendered frame. See the [timing observations](PERFORMANCE.md#return-to-watch). These tests use the emulator's silent audio sink.

With Android battery level simulated at 10%, Battery Saver enabled and a running-critical trim delivered, Android reported a sleeping screen and the playback clock advanced from 54,037 to 74,747 ms. Restored battery and display defaults after the run. System UI displayed a responsiveness warning during one emulator boot under host load. Suna's process exit history showed no ANR for this session.

## Power, interruptions and output

On the Android 15 emulator the audio meter was visible for Quiet Hours at 15 seconds. After switching Android Battery Saver on at a simulated 12% charge, the meter disappeared. A running-critical trim registered at level 15. Playback continued. Disabling Battery Saver brought back the meter and the same session played at 24 seconds. Reverted simulation settings. This test checks policy changes, not battery drain.

An inbound call through the emulator console gave the Android telecom service transient focus. Suna reported PAUSED at 36,626 ms during ringing and after the call was accepted. On disconnect, the same recording reported PLAYING at 36,629 ms. A second incoming call showed the corrected control and “Paused during interruption” on screen. The instrumentation suite also uses a transient Android audio focus request. It verifies automatic return, a manual Pause during the interruption and the preference to stay paused.

Android's output switcher displayed This phone and Connect a device. The audio test confirmed an actual AudioTrack route while playing. The unit tests cover mixed outputs, speaker selection overriding a headset prediction and unknown or idle routes. The virtual headphone insertion command produced no wired output on this emulator. Physical headphone and Bluetooth transitions, an actual call and listening quality remain open.

The complete run passed 40 JVM tests and 21 Android tests with no failures or skips. Video, playback recovery and both song overlap paths ran with the new routing observer.

## Format checks

The [codec test](../app/src/androidTest/java/com/suna/player/CodecTest.kt) ran 16 short synthetic files through Suna's playback service on Android 15. It records selected tracks, a first video frame and Media3's audio position callback separately. A progress indicator alone can advance without any output. These observations apply to this device and these specific encodings.

| Samples | Android 15 result |
| --- | --- |
| MP3, PCM WAV, 16-bit FLAC, 24-bit 96 kHz FLAC | Audio advanced on all four |
| AAC in ADTS and M4A, Ogg Vorbis, Ogg Opus | Audio advanced on all four |
| H.264 and AAC in MP4, MKV and MOV | Audio and picture on all three |
| VP9 and Opus in WebM, MPEG-4 Visual and MP3 in AVI | Audio and picture on both |
| ALAC in M4A, WMA v2, MPEG-2 video with MP2 in a program stream | No usable output. Stopped at zero and continued to a playable MP3 when queued |

The first ALAC and MPEG program stream runs showed an advancing clock even with no decoder selected. The engine now checks supported tracks after Media3 is ready. WMA failed at the container parser. Each unavailable sample produced an explanation, then the queue recovery check played the next item. A 96 kHz source playing through the emulator does not establish the output sample rate or bit depth.

The tagged FLAC and MP3 both yielded embedded lyrics and a track gain of −3.5 dB, ahead of album gain at −4 dB. The MP4 header check read H.264 at 192 × 108 and mono 44.1 kHz AAC without changing the current item. During manual playback of Amber Light, File details for Sajha showed H.264 at 960 × 540, AAC stereo and an English timed-text track. The mini player returned from the equalizer to one player screen and then back to File details.

The run passed all 40 JVM and 22 connected tests. Regenerate the decoder samples with `python3 tools/make_codec_samples.py` and FFmpeg with the encoders named in the script. The [artifact verifier](../tools/verify_artifacts.py) checks the installable archives for accidental sample files.

## Folder-only changes and private listening

Granted only Music/SunaTest on Android 15, leaving both media permissions denied. Adding a WAV and asking Android to index it initially left the app at 11 files even after the system listed the WAV. Manual refresh raised the count to 12. After the fix, removal and addition changed the count to 11 and 12 automatically. Removed the WAV while Suna was in the background. A hot return showed 11 files again. The permission check still reported both automatic grants denied.

A library test hides an overlapping recording through each access method. It checks the hidden mark, lookup map, a copy in another folder, the same filename on another drive and the unmerged setting. A playback test turns off history and resume, searches, plays, pauses and inspects Room and DataStore. It verifies that the queue has position zero and that the recording gained no search entry, play mark or resume point. Re-enabling the options stores new activity only.

## Mixed playlist editing

On Android 15, created Evening Ride while listening to a different queue. Picked Kathmandu at Dawn, two videos and Northbound across the video filter and a text search. Moved the first recording to the end, paused, force-stopped the app and verified the order on relaunch. The Room test checks both directions, an unavailable file between the endpoints and an unchanged playing queue.

At 320 dp width and 160% text, the title broke mid-word and Shuffle wrapped. Moved the view and order controls below the artwork. Rechecked at 160% and 200%, selected a song, opened the mini player and returned to the same selection. The Compose test also recreates the activity with a selected video hidden by the Songs filter. It verifies the saved URI and the exclusion of that entry on reopening the picker. [See the screens](GALLERY.md#make-a-collection).

## Play next during shuffle

An insertion at the next original index with Media3's default shuffle order placed the new item next in just 21 of 100 deterministic seeds. The test used order `[2, 0, 3, 1]`, current index 2 and `cloneAndInsert(3, 1)` with seeds 0 through 99. This isolated the order calculation from playback.

The JVM suite exercises 6,480 insertions across queues of one to 80 items. It checks placement after the current occurrence and at the end, preserving the remaining order. The service test adds the same clip twice, advances, moves an item, removes the preceding row, checks saved ranks and turns off shuffle.

On Android 15, moved After Rain from fifth to next in a nine-song shuffled queue. Paused Sajha at 13,794 ms, force-stopped Suna and reopened it. The saved position and nine ranks matched. The Android media session Next command started After Rain and the queue highlighted the second row.

The Android test runner initially loaded an older serialization library than Room's schema reader required. Aligning the debug build with that reader let the [version 1 migration test](../app/src/androidTest/java/com/suna/player/MigrationTest.kt) open a real database, validate the migrated schema and check repeated queue rows, position and listening mode. The production dependency set stayed unchanged. The full rerun passed 44 JVM and 26 Android 15 tests with zero skips.

## Android 8 playback and legacy storage

On 29 December 2026, an AOSP Android 8.0 x86_64 emulator at 900 × 1950 and 360 dpi found nine songs and two videos after the single storage prompt. The first MP3 from Library, Amber Light, triggered a native crash in `libstagefright`. The Google OMX decoder switched from PCM float to PCM16. With integer output on Android 8, the same song played from the same row. Played Sajha (Live Session), switched from Watch to Listen and turned off the screen. While Android reported Asleep, media commands paused at 10,448 ms, resumed and paused at 14,140 ms. Suna restored the video at 14,140 ms after a force-stop.

The tests publish unique files through the media scanner on Android 8 and 9. They check each returned URI against the created path before cleanup. On newer systems they use pending MediaStore entries. No production write permission is involved. The first Android 8 codec test expected FLAC playback on a system with a FLAC encoder alone. The revised test checks decoder availability on API 26, requires FLAC playback from [API 27](https://developer.android.com/media/media3/exoplayer/supported-formats) and tests error reporting and recovery after each unavailable format.

Eleven of the sixteen samples played on Android 8.0. MP3, WAV, AAC in M4A, ADTS, Vorbis and Opus produced audio. MP4, MKV, MOV, WebM and AVI produced audio and video. Both FLAC samples, ALAC, WMA and the MPEG program stream reported errors. Each advanced to a playable MP3 when queued with one.

WAV crossfade worked on the first try. MP3 initially mixed zero frames. The older decoder supplied a final buffer after the stream offset changed. An intermediate fix mixed the audio but moved the title to the third song before the old output finished. With the clock correction, a diagnostic run wrote 396,898 stereo frames at 44.1 kHz for the first two songs. Android started the 48 kHz output 9,130 ms after the first play call. Suna reported the new item after 9,132 ms from its initial playing state. These separate timing observations measure the software path. Acoustic timing still needs hardware.

An early Gradle run reported success despite an APK install failure and an XML count of zero. Reproduced that failure and verified that the new guard rejected it. Used a clean installation for the repeat.

The rerun passed all 45 JVM tests and all 26 Android 8.0 cases with zero errors, failures or skips. The Watch transition recorded 158 ms to the first frame, 642 ms of media progress in 645 ms elapsed, zero audio underruns and zero rebuffers. The final overlap checks mixed 44,100 WAV frames and 44,102 MP3 frames. The third track started at 9,102 ms and 9,125 ms respectively. A MediaStore query found zero rows in the test package’s media directory after teardown.

## Android 9 follow-up

The Android 9 AOSP x86_64 system also crashed on the MP3 decoder's switch from floating-point output to integer samples. Extended integer output through Android 9. With this change, all 26 tests passed without skips. The 16-bit and 24-bit FLAC files played on this device. The WAV and MP3 transitions mixed 44,100 and 44,102 frames. The Watch transition test measured 226 ms to the first frame, no audio underruns and no rebuffers. There were no test rows left in MediaStore.

## Effects on standard audio

A stronger codec assertion caught a 16-bit FLAC file playing without the PCM effects on Android 15. Media3 can request float samples from a decoder when the output supports them. The player now asks for integer PCM when decoding a standard-precision source. High-resolution source formats retain their existing path.

On the AOSP Android 10 x86_64 emulator, MP3, WAV, 16-bit FLAC, AAC, Vorbis, Opus and the MP4 soundtrack all reached the PCM16 stage. The 24-bit 96 kHz FLAC advanced with PCM16 processing bypassed. The output route sets the final precision. All 26 Android 10 tests passed, including the MP3 transition at 9,125 ms and the Watch switch with zero underruns and zero rebuffers.

## Genres and first launch

Android 10 stored five genre names for the eight tagged songs in the test library. Querying a genre column on the audio table failed there. A new test using an MP3 tagged Jazz reproduced an empty genre after refresh. The indexer now reads the per-volume genre table on older Android versions. The repeat confirmed the tag and matched a lowercase search query. In the running app, Library showed Ambient, Electronic, Folk, Indie, Jazz and an Unclassified group. Both the Jazz collection and search returned Kathmandu at Dawn and After Rain.

With storage access granted before first launch, the welcome action previously opened Android app settings. After the correction, **Open library** led to the eleven local recordings. The navigation test recreates the activity before tapping this action. All 28 connected Android 10 cases passed with zero skips, including the new genre check, welcome path and a nonzero level reading from the AAC video soundtrack.

The Android 15 rerun also passed all 28 cases. Checked the new welcome action with both grants already present and the two-row Videos library. In a fresh 900 × 1950 recording, Sajha continued from 0:12 to 0:22 across Watch, Listen and Watch. Checked all 198 frames in a 540 × 220 rectangle inside the preview. No black frame met FFmpeg’s 97% black-pixel threshold at 12% luma. A debug launch under concurrent Gradle load logged 97 skipped frames before recording. See [minified performance tests](PERFORMANCE.md) for isolated measurements.

## Minimizing a video

On 29 December 2026 a video-only MP4 continued to play on Android 8.1 AOSP x86_64 when its last preview was removed while Suna stayed open. The matching MP4 with a soundtrack correctly continued. The [regression tests](../app/src/androidTest/java/com/suna/player/RecoveryTest.kt) now check overlapping surfaces, a 100 ms handoff gap, minimizing, restoring without autoplay and explicitly resuming the video.

After the change, both cases passed on Android 15 AOSP x86_64. The 12 tests in RecoveryTest, EngineTest and NavigationTest passed with zero skips, including background track selection and controller actions. The display check on return to Watch recorded 472 ms to the first frame. The media clock and elapsed time both advanced 1,111 ms with zero rebuffers and zero audio underruns. The 45 JVM tests passed. Both emulators used 900 × 1950 at 360 dpi and software rendering.

## Removable storage

On 29 December 2026, used the [Android virtual disk](https://source.android.com/docs/core/storage/adoptable) on an isolated Android 15 AOSP x86_64 emulator. The 511 MB portable volume contained one synthetic MP3. The primary volume held nine songs and two videos. The [playlist captures](GALLERY.md#a-drive-comes-back) show a phone MP3, the card MP3 and a phone video in that order.

- With the phone track playing, ejecting the drive removed the card track from the queue. The persisted playlist still held all three URIs in order. Mounting the drive restored the middle track to the playlist and left the two-item queue alone.
- Ejecting during card playback originally closed Suna. Android logged an open file descriptor on the drive and sent the process an interrupt 79 ms after announcing ejection. The service now closes the active source in response to the storage event. The same process survived separate foreground and screen-off ejects. Both stopped playback. Android's Play command then started the next recording with the screen asleep.
- With the next card track already open for buffering, ejecting left the phone track playing. The published position advanced from 103,101 to 109,263 ms. The next file became the local video.
- With both MediaStore and a folder grant, removing the card originally left one stale item visible. After the fix, both rows became unavailable. The count dropped from 12 to 11. Mounting restored 12 visible items with no duplicate. The player also survived an eject with only the document grant and all three media permissions denied.
- On relaunch with the drive missing, Home and Library explained how to reconnect. With media access restored, the playlist showed two of three recordings. Reconnecting restored all three without another prompt. Verified the idle video cover without an indefinite loading indicator.

These checks use software storage events. Repeat with real SD and USB hardware, including abrupt removal, different devices and filesystems.

## Reconnecting a card on Android 8.1

The Android 8.1 AOSP x86_64 emulator (API 27, 900 × 1950, 360 dpi) used the system virtual disk with a portable volume. I added a synthetic 130-second MP3, **Trail Card**, and marked it as a favorite. Android closed the volume while the track was playing. The process survived and the remaining eleven queue entries stayed paused. On remount MediaStore changed the ID from 89 to 93. The favorite remained on the unavailable row.

Two new [Room checks](../app/src/androidTest/java/com/suna/player/LibraryTest.kt) failed against the previous APK. All six library checks passed with the new matching rules. These include a playlist without a favorite, a conflicting destination and a second remount. The tests check bookmarks, play count, custom title, lyrics, resume point, repeat occurrences and shuffle ranks.

In the app I saved the twelve-item queue as **Hills**. Removing the active drive left **11 of 12 available**. After remount Android assigned ID 101. The MP3 returned as the first entry, still marked as a favorite, with the recorded 22,325 ms position. The active queue stayed paused on **After Rain**. The next eject happened with the screen off. Android assigned ID 110 after the mount scan finished. A manual refresh recovered the song, revealing that the background scan could miss files published just after the mount event.

Suna now requests one more check on return after a drive change. All ten index and library tests passed, including a new late-publication check. In the repeat run the emulator reported **Asleep** for eject and remount. The same process survived. Before wake, Android listed ID 125 while Room still held the unavailable ID 110. After wake, Room had moved the first slot, favorite, three plays and 19,630 ms position to ID 125. **Hills** showed all twelve entries without a manual refresh. **After Rain** was still paused. The test verified the stored position. Selecting a short song starts it at the beginning.

## Android 10 card check

On the Android 10 x86_64 emulator the system media provider restarted while the virtual disk was being set up, before installing Suna. After the provider indexed **Trail Card**, Suna identified volume `6bd0-12fb` and folder `Music/SunaCard`. The twelve-entry **Sundown** playlist showed **11 of 12 available** when I ejected the active card. On remount, MediaStore kept ID 82. The song returned to the first slot with its favorite and 25,110 ms saved position.

Repeated eject and remount with Android reporting **Asleep**. Suna kept the same process. On wake **Cloud Atlas** was paused, the playlist still had twelve members, and the card track kept the first position, two plays and its favorite. The provider did not crash again during these checks. The [Android 8.1 run](#reconnecting-a-card-on-android-81) covers the case where Android replaces the ID.

## Android 11 and 12

All 34 tests passed on each of the API 30, 31 and 32 AOSP x86_64 images at 900 × 1950 and 360 dpi. The [measurements](COMPATIBILITY.md) include the return to Watch, two audio overlaps and the 2,000-item queue. On Android 12 an initial ADB transfer ended early. Verified the nine song and two video rows after retrying the transfer, before running the suite.

On Android 12L, Android's audio service reported `mHasSpatializerEffect:false`. During playback of **Cloud Atlas**, the Equalizer displayed **This device has no system spatial audio**. The session stayed in the playing state. This checks the unavailable route only.

## Android 13 audio access

The API 33 x86_64 image passed all 34 tests. On a fresh install I allowed Music and audio and denied Photos and videos in the two Android dialogs. Room contained exactly nine accessible audio rows and no videos. The Videos tab had a generic empty message even though video permission was off. The system media panel showed **After Rain** and its cover. Tapping Pause changed the session to paused at 22,942 ms. Tapping Play returned it to playing at 23,000 ms. The queue held nine entries.

## Guidance for limited libraries

On the same Android 13 emulator (900 × 1950, 360 dpi), installed the new debug APK over the prior build. Audio access stayed on and video access stayed off. **Library → Videos** explained the missing permission. **Manage library → Media access** led to Android settings. After allowing Photos and videos, [both videos appeared](GALLERY.md#choose-what-to-share). **After Rain** was still paused in the same nine-song queue.

With the **Music video** switch off for **Sajha**, the empty category led back to Videos. Enabling the switch in the video menu returned Sajha to Music videos. Saved the queue as **Riverside** and selected **Cloud Atlas** in the playlist picker. The Songs filter explained that the playlist already contained all available songs. Switching back to Videos kept the selection. After adding the video and revoking audio access, Riverside retained ten slots with one available. The Songs tab and the picker both explained that audio access was off.

At 200% font scale in landscape, the original picker showed its illustration with the action below the fold. On the new APK, **Manage library** and **Choose lyrics** for **Cloud Atlas** both fit beside their explanations. [Compare the two views](GALLERY.md#small-screens-and-larger-text). Opening **Manage library** and pressing Back kept Riverside and the Songs filter. Verified the smaller illustration at 100% and the full artwork in portrait at both font scales. Restored default display settings before the clean test run.

## Selected videos and private listening on Android 14

All 34 tests passed on the API 34 x86_64 AOSP emulator at 900 × 1950 and 360 dpi. The [results](measurements/connected/api34.json) include Watch, the one-second overlaps and the queue. A separate clean install exercised Android's selection dialogs.

1. Allowed Music and audio, chose **Select photos and videos** and shared only **Cloud Atlas**. Android granted `READ_MEDIA_VISUAL_USER_SELECTED` and withheld `READ_MEDIA_VIDEO`. Room showed nine accessible songs and one video.
2. Chose **File details → Hide from library** and confirmed. The empty Videos tab explained that Android shared only selected videos. **Manage library → Media access** opened Android's prompt to select more.
3. Shared **Sajha**. Room now had two accessible videos, while only Sajha appeared in the library. Re-enabling Cloud Atlas in **Duplicates and hidden files** showed both recordings. The full video grant remained off.
4. Turned off **Remember history** and opened History. **Privacy settings** returned to the correct switch. Played Sajha, switched to Listen and put the display to sleep. With Android reporting `Asleep`, two pauses around a system Play command gave positions of 16,889 and 22,289 ms. On wake the player showed 0:22. Watch displayed the paused picture at the same position.
5. Room still contained both queue rows. The sum of plays, latest history timestamp and daily listening row count were all zero. History continued to show **History is off**. Resume positions use a separate preference.

## Fullscreen orientation on Android 16

On an AOSP x86_64 API 36 phone at 900 × 1950 and 360 dpi, paused **Sajha**, entered fullscreen, tapped Rotate, then locked and unlocked the controls. The previous build changed Android's orientation request from sensor landscape to locked to unspecified. The video returned to portrait. At 1620 × 2160 (720 dp smallest width), Android ignored the same landscape request, leaving a visible button with no effect.

The new APK restored sensor landscape after unlocking. The screen stayed at 90° and the picture stayed paused at 0:01. Exiting fullscreen restored the activity's original unspecified orientation and the display returned to portrait. At 720 dp, rotation was left to Android with no inactive button. Rotating the display while locked kept the paused frame and the unlock control visible. Unlocking restored playback, captions, speed, aspect ratio and other controls. Reducing the display to 400 dp restored Rotate.

During the manual setup Android logged a startup timeout in `com.android.systemui`. The emulator recovered after selecting Wait. Reset display size, user rotation and font scale and restarted the emulator before running the suite.

The clean boot and test run recorded no crash or ANR events in Android's event log. All 34 connected tests passed. [Watch took 580 ms](measurements/connected/api36.json) with no audio underrun or rebuffer. The 2,000-item queue started playback in 402 ms.

## Android 17 first launch in airplane mode

On a Google APIs x86_64 Android 17 system image with simulated 16 KB userspace, enabled airplane mode before starting Suna. The device reported `getconf PAGE_SIZE` of 16,384 bytes and a 4 KB kernel page size. The display was 900 × 1950 at 360 dpi.

With only video access granted before first launch, **Open library** went directly to two videos. With only audio access on a fresh installation it went to nine songs. Verified the grants again after entry. Android showed no prompt for the other permission. The earlier APK on Android 16 had requested audio on the video-only install. The Compose test separately exercises audio, video, selected videos and audio with selected videos by changing the welcome screen state before restoring real grants.

## Recovering a video decoder on Android 17

The first direct instrumentation run executed 34 tests and failed five. The decoder, playback, navigation and two minimize tests failed. **Sajha** also failed during manual Watch at 0:00. Switching to Listen and tapping Play worked. The logs showed that `c2.goldfish.h264.decoder` initialized, failed to queue codec configuration data and raised `ERROR_CODE_DECODING_FAILED`. Simply enabling initialization fallback had left this failure unhandled.

With [one retry](ARCHITECTURE.md#listening) in place, the same system image and fixtures passed all 34 tests without skips in airplane mode. Android's `c2.android.avc.decoder` and `c2.android.vp9.decoder` took over from the failing Goldfish components. MP4, MKV, MOV, WebM and AVI all produced sound and picture. Watch returned in 891 ms with zero rebuffers or audio underruns in this transition. [Measurements](measurements/connected/api37-16kb.json) came from the [direct runner](COMPATIBILITY.md#run-the-apks-directly). The new verifier also rejected the original failed run.

| [Video access only](screenshots/video-only-start.webp) | [Listen paused at 0:03](screenshots/listen-paused.webp) | [Watch paused at 0:03](screenshots/watch-paused.webp) |
| --- | --- | --- |
| ![Suna in airplane mode offers Open library for videos](screenshots/video-only-start.webp) | ![Paused Sajha in Listen with cover art](screenshots/listen-paused.webp) | ![Sajha still paused after the alternate video decoder displayed a frame](screenshots/watch-paused.webp) |

In a separate manual test, paused Sajha in Listen and switched to Watch. The H.264 failure and change of decoder both appeared in the log. The one-item queue stayed paused and the app showed 0:03 before and after. Android reported 3,450 and 3,552 ms respectively. Pressing Play then advanced to 6,505 ms. This checks recovery near the playhead. It does not establish sample-accurate recovery.

## Standard Android 17 image

The Android 17 AOSP x86_64 API 37.2 emulator reported 4 KB app and kernel pages at 900 × 1950 and 360 dpi. Checked the APK and test APK checksums against the previous run. All 34 tests passed in airplane mode, with zero skips and no crash or ANR events. The [standard image](measurements/connected/api37.json) used Android's AVC decoder without a runtime decoder error. It played the same 13 samples, and Watch returned in 791 ms. The two Android 17 images differ in system builds and decoder implementations as well as page sizes.

## Decoder recovery regression runs

The [Android playback checks](COMPATIBILITY.md) include six complete runs of the same pair of APKs from [9d23d93](https://github.com/shresthashim/suna/commit/9d23d93553071170a2e440c25623ba9e90c1108b). Android 8.0, 8.1, 9 and 10 ran through Gradle. The two Android 17 images ran AndroidJUnitRunner directly. Each x86_64 emulator used 900 × 1950 pixels at 360 dpi.

All six passed 34 tests each, for 204 executions with no skips. Each tested 16 sample files. Returning from Listen to Watch took 221–891 ms to the first frame, with no rebuffers or audio underruns during those switches. Android 10 recorded an unrelated Messaging app crash before instrumentation started.

| File | SHA-256 of the tested build |
| --- | --- |
| Debug APK | `442afead32e2732632e3145053c90c35a7aa716886902ead913b59034e82628e` |
| Instrumentation APK | `9e856348ad692cc2bb61b769396ec8bcdc2298ef04c3f9d8965031ceb542faf7` |

The Android 11 repeat did not produce a verified report. The Gradle connection ended during the run. The runner logged a Media3 listener cleanup on its test thread and a disconnected UI automation session. A direct retry reached Watch but ended before results could be verified. Neither attempt counts toward the total. Separately, Android 11's Bluetooth service threw an exception in `MediaPlayerWrapper.isMetadataSynced` during rapid changes to the queue. Check the platform queue and headset controls on a Bluetooth-enabled device before release.
