[![suna. · Just listen. A persimmon sun rises over the grooves of a record.](brand/feature.png)](docs/GALLERY.md)

# Suna Player &nbsp; सुन

**One offline library for your songs and videos.** Start a live session, tap **Listen**, and slip your phone into your pocket. The sound keeps playing when the screen locks. Tap **Watch** to pick up the picture at the same point.

[See the gallery](docs/GALLERY.md) &nbsp; · &nbsp; [Build and install](#build-and-install) &nbsp; · &nbsp; [Try the sample library](#try-the-sample-library) &nbsp; · &nbsp; [Read the test report](docs/TEST_REPORT.md)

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
- **Play from the launcher.** Pin the resizable player widget or long-press Suna for Search, Library, and Favorites.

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

## Privacy by design

Suna has **no Internet permission, ads, accounts or analytics**. The [Android manifest](app/src/main/AndroidManifest.xml) declares the permissions. Media discovery, recommendations and listening history run on the device. Title and artist edits live in Suna's database. Your original recordings stay untouched.

Turn off history or clear it in **Settings → Privacy & backup**. To stop saving positions, turn off **Settings → Playback → Resume playback**. The queue stays in order. Backups and playlists can contain filenames, folders and listening details. Pick a local destination in the system file chooser to keep exports on the device.

## Build and install

**Android 8.0+** &nbsp; · &nbsp; `com.suna.player` &nbsp; · &nbsp; Kotlin and Jetpack Compose

This is a development build. The [release checklist](docs/RELEASE.md) tracks name clearance, physical device testing and production signing. There is no public store release.

Install JDK 21 and the Android SDK. Set `ANDROID_HOME` and put `sdkmanager` and `adb` on your path. The first build downloads the pinned Gradle distribution and dependencies.

```sh
git clone https://github.com/shresthashim/suna.git
cd suna
sdkmanager "platform-tools" "platforms;android-37.1" "build-tools;36.0.0"
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Launch **Suna** and choose **Allow media access** or **Choose a folder**. If Android already shares songs or videos with Suna, tap **Open library**. Open a video from Library and switch between **Watch** and **Listen**. To make audio the default, enable **Settings → Playback → Listen to videos by default**.

<details>
<summary><strong>Build checks and unsigned release outputs</strong></summary>

Run connected tests on a dedicated emulator or test device with no prior Suna install. Android's test runner installs and removes the application. Keep personal app data on a different device.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease :app:bundleRelease
```

| Output | Path |
| --- | --- |
| Installable debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Unsigned release APK | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| Unsigned Android App Bundle | `app/build/outputs/bundle/release/app-release.aab` |

A release needs the maintainer's signing key. Keep credentials outside the repository. See [release preparation](docs/RELEASE.md).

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

## Explore the project

| Start here | What you’ll find |
| --- | --- |
| [Feature report](docs/FEATURES.md) · [Product](docs/PRODUCT_SPEC.md) · [Design system](docs/DESIGN_SYSTEM.md) | What works, how to try it, three identity studies and design tokens |
| [Architecture](docs/ARCHITECTURE.md) · [Stack](docs/TECH_STACK.md) | Storage, queue ownership, audio processing and Android compatibility |
| [Research](docs/RESEARCH.md) · [Versions](gradle/libs.versions.toml) · [Licenses](docs/DEPENDENCIES.md) | Source references, pinned dependencies and license inventory |
| [Android versions](docs/COMPATIBILITY.md) · [Tests](docs/TEST_REPORT.md) · [Performance](docs/PERFORMANCE.md) · [Known issues](docs/KNOWN_ISSUES.md) | Checks on Android, launch and search measurements, and hardware limits |
| [Progress](docs/PROGRESS.md) · [Tasks](docs/TASKS.md) · [Changes](CHANGELOG.md) | Completed work and outstanding release gates |

[![Suna contour mark](brand/suna.svg)](docs/DESIGN_SYSTEM.md)
