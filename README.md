[![suna. · Just listen. A persimmon sun rises over the grooves of a record.](brand/feature.png)](docs/GALLERY.md)

# Suna Player &nbsp; सुन

**Your music and videos, offline first.** Open a concert video, tap **Listen**, and slip your phone into your pocket. The sound keeps playing when the screen locks. Tap **Watch** to pick up the picture at the same point.

Want something new? [Search Audius](#listen-beyond-your-library) without a Suna account, mix a stream with songs on your phone or pin one of [six widgets](#six-home-screen-widgets). You choose when to enable online music.

[![Download the Suna APK for Android](brand/download-apk.svg)](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/suna-0.2.0-preview.1.apk)

**Android 8.0+** &nbsp; · &nbsp; **[Download APK · 3.5 MB](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/suna-0.2.0-preview.1.apk)** &nbsp; · &nbsp; [0.2.0 Preview 1](https://github.com/shresthashim/suna/releases/tag/v0.2.0-preview.1) &nbsp; · &nbsp; [Install help](#install-on-android) &nbsp; · &nbsp; [SHA-256](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/SHA256SUMS)

<details>
<summary><strong>Scan with your phone to open the release</strong></summary>

<a href="https://github.com/shresthashim/suna/releases/tag/v0.2.0-preview.1"><img src="docs/releases/preview-0.2.0.png" width="196" height="196" alt="QR code for Suna 0.2.0 Preview 1 on GitHub"></a>

Choose [`suna-0.2.0-preview.1.apk`](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/suna-0.2.0-preview.1.apk) under **Assets**.

</details>

[Six widgets](#six-home-screen-widgets) &nbsp; · &nbsp; [Gallery](docs/GALLERY.md) &nbsp; · &nbsp; [Build from source](#build-and-install) &nbsp; · &nbsp; [Sample library](#try-the-sample-library) &nbsp; · &nbsp; [Test report](docs/TEST_REPORT.md)

| Home | Now playing | Library |
| :---: | :---: | :---: |
| [![Home with साँझ featured on a record sleeve](docs/screenshots/home.webp)](docs/screenshots/home.webp) | [![Amber Light with artwork colors and playback controls](docs/screenshots/now-playing.webp)](docs/screenshots/now-playing.webp) | [![A grid of music and video covers](docs/screenshots/library.webp)](docs/screenshots/library.webp) |

## From screen to pocket

| Watch · 0:16 | Listen · 0:17 | Tune the sound |
| :---: | :---: | :---: |
| [![Sajha playing in the video preview](docs/screenshots/watch.webp)](docs/screenshots/watch.webp) | [![The same recording one second later in listening mode](docs/screenshots/listen.webp)](docs/screenshots/listen.webp) | [![Acoustic preset and nine-band equalizer](docs/screenshots/equalizer.webp)](docs/screenshots/equalizer.webp) |

The first two images are consecutive captures of **Sajha (Live Session)** in the Android app. A single Media3 player keeps the queue and playback position. Listen mode disables video decoding. The same happens when the video leaves the screen, unless you keep watching in picture-in-picture.

<details>
<summary><strong>See Watch → Listen → Watch in nine seconds</strong></summary>

Follow the clock from 0:12 to 0:21. This silent recording comes from a single run on the Android 15 emulator.

[![Sajha continues playing while the preview becomes cover art and then returns to video](docs/screenshots/watch-listen.gif)](docs/screenshots/watch-listen.gif)

</details>

- **Bring your own collection.** [Choose what to share](docs/GALLERY.md#choose-what-to-share) with Android media access or a folder. Search by artist, album, genre, playlist, folder or filename. [Build a playlist](docs/GALLERY.md#make-a-collection) from both songs and videos. Change the order while your current queue keeps playing. [Unplug a drive](docs/GALLERY.md#a-drive-comes-back) and its tracks keep their places in the playlist.
- **Find the moment again.** Tap a timed lyric, bookmark a long recording, repeat a passage between A and B, or fall asleep at the end of a track.
- **Shape the sound.** Save an EQ preset, overlap compatible songs by up to four seconds, adjust preamp, balance, stereo width, pitch and speed, or leave the audio controls flat. Decoder and output capabilities depend on the device.
- **Make it yours.** Pick dark, AMOLED, light or adaptive appearance. Set an accent or borrow color from a cover. Choose which sections appear on Home.
- **See what’s next.** Even on shuffle, the queue shows the order you’ll hear. Drag a handle or tap it for **Play next**. Turn shuffle off to return to the underlying list.
- **Play from the launcher.** Pin a [home screen widget](#six-home-screen-widgets) or long-press Suna for Search, Library, and Favorites.

[![Landscape player showing a local music video with transport and subtitle controls](docs/screenshots/fullscreen.webp)](docs/GALLERY.md)

<details>
<summary><strong>See Suna on a tablet and with larger text</strong></summary>

[![Suna Home on a tablet, with recent additions next to Northbound](docs/screenshots/tablet-home.webp)](docs/GALLERY.md#a-wider-library)

The library switches to two columns on wider screens. On narrow phones, larger text gets more space around the cover, video controls and listening chart. [See the compact layouts at 160% and 200% text size](docs/GALLERY.md#small-screens-and-larger-text).

</details>

<details>
<summary><strong>Which formats played in testing?</strong></summary>

The [format comparison](docs/COMPATIBILITY.md#decode-results) follows 16 test recordings across Android versions. MP3, WAV, AAC, Vorbis and Opus played on every image tested. FLAC played from Android 8.1 onward. The MP4, MKV, MOV, WebM and AVI samples produced sound and picture. The ALAC, WMA and MPEG program stream samples produced no output.

A filename alone doesn’t tell you the codec. Open **File details** to inspect the tracks without stopping your current song. [See the exact combinations and recovery checks](docs/TEST_REPORT.md#format-checks).

</details>

## Listen beyond your library

| Search online | Build a local radio mix | Replay a day |
| :---: | :---: | :---: |
| [![Online song search and a weekly chart](docs/screenshots/online-search.png)](docs/ONLINE.md) | [![On-device radio suggestions with reasons](docs/screenshots/local-radio.png)](docs/FEATURES.md#rediscover-your-library) | [![Listening calendar with a day selected](docs/screenshots/calendar.png)](docs/GALLERY.md#search-rediscover-and-replay) |

Choose **Search → Online → Enable online music** to listen to public songs from Audius. You can skip media access on the welcome screen. Search by song or artist, paste a public Audius link, or choose a chart by genre. Tap a result to listen with the same player, queue and lock-screen controls you use for local files.

- **Song radio** previews related music before changing your queue.
- **Playlists** shows the playable track count before you save a list. Mix streams with your own songs and videos.
- **Downloads** finds original files artists have made available publicly. Save one in Music, give Suna access to it, and play the device copy in airplane mode.
- **Lyrics** lets you ask LRCLIB for a matching recording. Your own LRC files take priority.

Choose **Other versions** in the player to change the current recording without rebuilding your queue. **Share song link** sends the public Audius page to Android’s share sheet.

Catalog availability varies. **Search YouTube Music** opens another app or browser. [Online listening guide](docs/ONLINE.md)

## Rediscover music you own

- **Build a mix around one song.** Tap **⋯ → Song radio** on a local track. See why each recording fits, skip a suggestion, then play the mix or save a playlist. Tap **+** in a playlist for suggestions from your own library.
- **Bring your playlists.** Review M3U, M3U8, CSV or TSV files. Choose between recordings with the same name and see which songs are missing before saving.
- **Revisit a day.** Open **Home → Listening stats → Month**. Enable day replay to remember which songs you play from then on. Details stay on this device for up to 90 calendar days. [How it works](docs/FEATURES.md#rediscover-your-library)

## Six home screen widgets

<a href="docs/GALLERY.md#six-home-screen-widgets"><img align="right" width="190" src="docs/screenshots/widgets.png" alt="The six running Suna widgets in an Android test host"></a>

Open **Settings → Home screen widgets** to preview each style. Pin several at once. Every widget follows the same queue, even when you’re listening to a video.

| Style | On your home screen |
| --- | --- |
| **Minimal** | A slim player with artwork and transport controls |
| **Artwork** | A larger cover and a heart to save a favorite |
| **Vinyl** | Tap the record to play or pause |
| **Lyrics** | Follow a timed line and tap to open the full lyrics |
| **Quick mix** | Start Daily mix, Favorites, Forgotten favorites or a saved playlist |
| **AMOLED** | White controls on pure black |

[See the gallery and pinned widgets](docs/GALLERY.md#six-home-screen-widgets) · [Sizes and controls](docs/FEATURES.md#home-screen-widgets)

<br clear="right">

## Privacy by design

Suna starts offline. **No Suna ads, account or analytics.** The [Android manifest](app/src/main/AndroidManifest.xml) declares Internet access for optional online features. Local media discovery, device search, listening history and library recommendations run on your phone. Files and personal edits stay there.

Turning off **Settings → Privacy & backup → Online music** stops streams and clears online session data. It keeps playlist entries and favorites so you can find them when you reconnect. [See which actions contact Audius, LRCLIB and YouTube Music](docs/ONLINE.md#what-leaves-the-phone).

Turn off history or clear it in **Settings → Privacy & backup**. To stop saving positions, turn off **Settings → Playback → Resume playback**. The queue stays in order. Backups and playlists can contain filenames, folders and listening details. Pick a local destination in the system file chooser to keep exports on the device.

## Install on Android

1. [Download the Suna APK](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/suna-0.2.0-preview.1.apk) on your phone. One file works on 32-bit and 64-bit ARM and x86 devices.
2. Open the APK in **Downloads** and tap **Install**. If Android asks, review the [install permission for your browser or file manager](https://support.google.com/pixelphone/answer/7391672). You can switch it off again after installation. Keep Play Protect enabled.
3. Open **Suna**. Tap **Allow media access**, **Choose a folder** or **Skip for now**. You can stream from **Search → Online** without granting access to your files. If you already granted access, tap **Open library**.
4. Pick a video in **Library → Videos**, tap **Listen** and lock the screen. Return to **Watch** to bring back the picture.

**Updating from 0.1.0 Preview 1?** Save a local backup in **Settings → Privacy & backup**, open the APK and choose **Update**. Keep Suna installed. Your existing player widget becomes Minimal.

This preview adds Internet permission for optional online features. It starts offline, uses the same development certificate as the previous GitHub preview and has debugging disabled. Android can refuse updates signed with a different key. [Check what a backup includes](docs/ARCHITECTURE.md#portable-library-backup) before removing an existing install.

<details>
<summary><strong>Check your download or troubleshoot installation</strong></summary>

Download the [checksum file](https://github.com/shresthashim/suna/releases/download/v0.2.0-preview.1/SHA256SUMS) into the same folder as the APK. On Linux, run `sha256sum -c SHA256SUMS`. The expected SHA-256 for 0.2.0 Preview 1 is `cf32b0d31a5da4229feb887068a6f369cd3074a3004282fdc185d501484cffe8`.

- **App not installed** — Check for a different Suna installation, a newer version, limited storage or a device policy. Keep your library backup and existing installation until you know why Android refused the update.
- **No songs or videos** — Open **Settings → Media library**, check access and filters, and refresh. On recent Android versions, video and music permissions are separate.
- **A saved song shows an ID** — Turn on online music and tap **Refresh saved titles**. Suna keeps the title and artwork for the session. A saved stream needs an Internet connection.
- **A file won’t play** — Open **File details** to check its tracks. [Compare the tested formats](docs/COMPATIBILITY.md#decode-results). Device decoders vary.

[Release notes](https://github.com/shresthashim/suna/releases/tag/v0.2.0-preview.1) &nbsp; · &nbsp; [Known issues](docs/KNOWN_ISSUES.md) &nbsp; · &nbsp; [Report a problem](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml)

</details>

## Build and install

**Android 8.0+** &nbsp; · &nbsp; `com.suna.player` &nbsp; · &nbsp; Kotlin and Jetpack Compose

For a ready-to-install build, use the [GitHub preview](https://github.com/shresthashim/suna/releases/tag/v0.2.0-preview.1). The commands below build a local debug APK. The [release checklist](docs/RELEASE.md) tracks name clearance, physical device testing and production signing.

Install JDK 21 and the Android SDK. Set `ANDROID_HOME` and put `sdkmanager` and `adb` on your path. The first build downloads the pinned Gradle distribution and dependencies.

```sh
git clone https://github.com/shresthashim/suna.git
cd suna
sdkmanager "platform-tools" "platforms;android-37.1" "build-tools;36.0.0"
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

To play videos as audio by default, enable **Settings → Playback → Listen to videos by default**.

<details>
<summary><strong>Build checks and unsigned release outputs</strong></summary>

Run connected tests on a dedicated emulator or test device with no prior Suna install. Android's test runner installs and removes the application. Keep personal app data on a different device.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assemblePreview :app:lintPreview
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease :app:bundleRelease :app:lintRelease
```

| Output | Path |
| --- | --- |
| Installable debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Installable local preview | `app/build/outputs/apk/preview/app-preview.apk` |
| Unsigned release APK | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| Unsigned Android App Bundle | `app/build/outputs/bundle/release/app-release.aab` |

A local preview uses your development key. A production release needs the maintainer's signing key. Keep credentials outside the repository. See [release preparation](docs/RELEASE.md).

The [performance guide](docs/PERFORMANCE.md) covers profile generation and Android Macrobenchmark. The benchmark app uses a separate package. Its test audio and benchmark tools stay out of the installable player.

</details>

## Try the sample library

The gallery uses original synthetic recordings, album covers and video clips. The app ships without sample tracks. To reproduce the collection, use Python 3 with NumPy and FFmpeg with MP3, AAC and H.264 encoders on a development machine.

```sh
samples="$(mktemp -d)"
python3 tools/make_fixtures.py "$samples"
adb shell mkdir -p /sdcard/Music/SunaTest
adb push "$samples"/* /sdcard/Music/SunaTest/
```

Use **Choose a folder** and select **Music → SunaTest**. Import `Trail.m3u8` from Playlists to hear two songs and a video together. Open **Amber Light → Lyrics** and choose `Amber Light.lrc` to try timed seeking.

## Feedback

If something goes wrong, [check known issues](docs/KNOWN_ISSUES.md) or [report a problem on GitHub](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml). Find your version in **Settings → About Suna**. Reports are public. Describe the steps and leave private filenames, recordings, logs and backups off the issue.

## Explore the project

| Start here | What you’ll find |
| --- | --- |
| [Online guide](docs/ONLINE.md) · [Widgets](docs/FEATURES.md#home-screen-widgets) · [Calendar](docs/FEATURES.md#rediscover-your-library) | Search and download limits, widget sizes, local mixes and how day replay works |
| [Feature report](docs/FEATURES.md) · [Product](docs/PRODUCT_SPEC.md) · [Design system](docs/DESIGN_SYSTEM.md) | What works, how to try it, three identity studies and design tokens |
| [Architecture](docs/ARCHITECTURE.md) · [Stack](docs/TECH_STACK.md) | Storage, queue ownership, audio processing and Android compatibility |
| [Research](docs/RESEARCH.md) · [Versions](gradle/libs.versions.toml) · [Licenses](docs/DEPENDENCIES.md) | Source references, pinned dependencies and license inventory |
| [Android versions](docs/COMPATIBILITY.md) · [Tests](docs/TEST_REPORT.md) · [Performance](docs/PERFORMANCE.md) · [Known issues](docs/KNOWN_ISSUES.md) | Checks on Android, launch and search measurements, and hardware limits |
| [Progress](docs/PROGRESS.md) · [Tasks](docs/TASKS.md) · [Changes](CHANGELOG.md) | Completed work and outstanding release gates |

[![Suna contour mark](brand/suna.svg)](docs/DESIGN_SYSTEM.md)
