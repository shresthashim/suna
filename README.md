[![suna. · Just listen. Stream music on Android, even with the screen off.](site/assets/share.jpg)](https://shresthashim.github.io/suna/)

# Suna Player &nbsp; सुन

**Stream YouTube Music with the screen off.** [Discover songs in 20 languages](#discover-songs-and-keep-listening), explore [Audius](#listen-beyond-your-library) or [download a song](#save-a-song-to-your-phone) for the trip home.

Suna starts offline. Open a concert video and tap **Listen** to keep the audio playing in your pocket. Tap **Watch** to bring the picture back. No ads or Suna account.

[![Download the Suna APK for Android](brand/download-apk.svg)](https://github.com/shresthashim/suna/releases/latest/download/suna.apk)

**[Download APK · 3.7 MB](https://github.com/shresthashim/suna/releases/latest/download/suna.apk)** · Android 8.0+<br>
[1.4.0 · Stable](https://github.com/shresthashim/suna/releases/latest) · [Install](#install-on-android) · [SHA‑256](https://github.com/shresthashim/suna/releases/latest/download/SHA256SUMS)

<details>
<summary><strong>Scan the release QR code</strong></summary>

<a href="https://github.com/shresthashim/suna/releases/latest"><img src="docs/releases/latest.png" width="196" height="196" alt="QR code for the latest stable Suna release on GitHub"></a>

Choose [`suna.apk`](https://github.com/shresthashim/suna/releases/latest/download/suna.apk) under **Assets**.

</details>

[Website](https://shresthashim.github.io/suna/) · [Online music](#listen-beyond-your-library) · [Six widgets](#six-home-screen-widgets) · [Gallery](docs/GALLERY.md) · [Build](#build-and-install) · [Tests](docs/TEST_REPORT.md)

| Home | Online | Library |
| :---: | :---: | :---: |
| [![Home with साँझ featured on a record sleeve](docs/screenshots/home.webp)](docs/screenshots/home.webp) | [![Online search, Discover, Made for You and the download manager](docs/screenshots/online-nav.png)](docs/screenshots/online-nav.png) | [![A grid of music and video covers](docs/screenshots/library.webp)](docs/screenshots/library.webp) |

## Listen beyond your library

Open **Search → Online → Enable online music**. A dedicated **Online** tab appears next to Home. YouTube Music opens first. Audius is one tap away. You can skip local media access on the welcome screen.

Search for a title or artist, paste a public song or playlist link, or browse the global charts. Switch from **Songs** to **Albums** and back. Suna keeps your results, loaded pages and scroll position for five minutes. Tap **Refresh** to search again.

- **Song radio** previews related music before changing your queue.
- **Playlists** let you review songs before saving a copy. Add local songs and videos to the same list.
- **Lyrics** lets you ask LRCLIB for a matching recording. Your own LRC files take priority.

Choose **Other versions** to change the current recording without rebuilding your queue. **Share song link** sends the public page to Android’s share sheet.

## Discover songs and keep listening

Start with **YouTube Music → Discover**. Your first **For you** mix brings Nepali and English songs together. Tap **Languages** to add Hindi or choose any one to three of the 20 languages. Suna remembers your mix. Switch between language tabs without waiting for another search.

**Infinite Discover** adds more songs as you scroll. Choose **Chill**, **Workout**, **Focus**, **Romantic**, **Travel**, **Party** or **Sleep** to change the mood. You can also tap **Load more songs**.

[**Made for You**](docs/ONLINE.md#made-for-you) builds a daily mix. Open it on Home for music on your phone or in Online for a mix from YouTube Music or Audius. **On repeat** brings back favorites. **Deep cuts** makes room for less familiar songs. Save a mix as a playlist to keep it.

| [Choose languages](docs/screenshots/languages.png) | [Play your mix](docs/screenshots/discover.png) | [See what’s next](docs/screenshots/autoplay.png) |
| :---: | :---: | :---: |
| ![Nepali, English and Hindi selected](docs/screenshots/languages.png) | ![The For you mix with Play all and individual language tabs](docs/screenshots/discover.png) | ![Infinite autoplay on with one upcoming song marked Autoplay](docs/screenshots/autoplay.png) |

Turn on **Queue → Infinite autoplay** to keep listening after your last song. Suna suggests one track at a time from the same service or your device. **Play next** takes priority. Remove a suggestion to finish the queue, or use the sleep timer to stop at the end of the song.

**Offline?** Open [**Home → Recommended songs**](docs/screenshots/recent-cards.webp). Suna ranks music on your phone using favorites and, if enabled, listening history. [How recommendations work](docs/ONLINE.md#where-recommended-songs-come-from) · [Autoplay controls](docs/ONLINE.md#infinite-autoplay)

## Save a song to your phone

1. Open **Online → YouTube Music**. Search for a song, then tap the orange arrow beside it or open **⋯ → Download audio**.
2. Choose **Opus**, **M4A** or **AAC** from the formats shown. Suna shows the source bitrate and size when known. It saves the audio without re-encoding.
3. On Android 10 and later, tap **Save to Music**. Find the song under **Library → Downloads** in Suna or **Internal storage → Music → Suna** in your file manager. Use **Choose location** on any supported version to pick a different folder.
4. Tap **Run in background** to leave the progress screen. Each file can be up to 256 MiB. When it finishes, play the saved file offline.

### Manage downloads

Open **Online** and tap the download arrow beside the service names. See what’s saving, cancel a download, or choose **Download on Wi-Fi only**. On Android 10 and up, queue up to 50 songs from a loaded album, playlist, chart or mix. Suna saves one file at a time.

Pause a Music save and tap **Restart** when you’re ready. The file starts again from the beginning. If Android stops Suna, interrupted Music saves can return paused. A folder chosen through the file picker needs to be selected again. [Download manager guide](docs/ONLINE.md#manage-downloads)

**If a file is declined after Save**, choose **AAC** when offered and tap **Save to Music** again. Suna keeps the same recording and asks before it changes format. [See the recovery screen](docs/GALLERY.md#search-and-save-to-your-phone).

**Fast Download** is optional for eligible Opus and M4A files. Suna remembers your choice for the next song. If two parts can’t be combined safely, it can retry once with a single request. Watch the speed and estimated time left as the file saves. The estimate needs a known file size. [See the transfer screen](docs/GALLERY.md#search-and-save-to-your-phone) · [Live file checks](docs/TEST_REPORT.md#live-music-and-file-checks)

| [Pick a recording](docs/screenshots/online-search.png) | [Choose a format](docs/screenshots/youtube-offer.png) | [Play it offline](docs/screenshots/youtube-saved.png) |
| :---: | :---: | :---: |
| ![Orange download arrows beside YouTube Music songs](docs/screenshots/online-search.png) | ![Opus, M4A and AAC choices with the bitrate and estimated size](docs/screenshots/youtube-offer.png) | ![Suna confirms the saved Opus file, sample rate and stereo channels](docs/screenshots/youtube-saved.png) |

**Audius originals** are in **Online → Audius → Downloads**. Look for the arrow on a track the artist has made available. Both catalogs use the same save locations. [File formats, audio quality and storage](docs/ONLINE.md#save-a-file-for-offline-listening) · [See the song menu](docs/GALLERY.md#search-and-save-to-your-phone)

## In the player

| [Today’s mix](docs/screenshots/made-for-you.png) | [Now playing](docs/screenshots/waveform.png) | [Background downloads](docs/screenshots/downloads.png) |
| :---: | :---: | :---: |
| ![Your blend, On repeat and Deep cuts](docs/screenshots/made-for-you.png) | ![Amber Light with its cover colors, waveform and timed lyrics](docs/screenshots/waveform.png) | ![A song saving while another waits in Downloads](docs/screenshots/downloads.png) |

- Swipe the cover or mini-player sideways to change songs. Swipe down on the cover to minimize, or up on the mini-player to expand.
- Drag the waveform to seek. Slide up during the drag for finer control. Peaks appear as supported audio plays on screen.
- Follow [timed lyrics](docs/screenshots/lyrics.png) or tap a line to jump there. Scroll ahead and the current line comes back into view after a short pause.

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

## Rediscover music you own

| Search online | Build a local radio mix | Replay a day |
| :---: | :---: | :---: |
| [![Search results on YouTube Music with download and playback options](docs/screenshots/online-search.png)](docs/ONLINE.md) | [![On-device radio suggestions with reasons](docs/screenshots/local-radio.png)](docs/FEATURES.md#rediscover-your-library) | [![Listening calendar with a day selected](docs/screenshots/calendar.png)](docs/GALLERY.md#search-rediscover-and-replay) |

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

Turning off **Settings → Privacy & backup → Online music** stops streams and pending downloads, removes online tracks from the active queue and clears saved online titles and cached covers. Your playlist entries, favorites and downloaded files stay on your phone. [See which actions contact YouTube Music, Audius and LRCLIB](docs/ONLINE.md#what-leaves-the-phone).

Turn off history or clear it in **Settings → Privacy & backup**. To stop saving positions, turn off **Settings → Playback → Resume playback**. The queue stays in order. Backups and playlists can contain filenames, folders and listening details. Pick a local destination in the system file chooser to keep exports on the device.

## Install on Android

1. [Download the Suna APK](https://github.com/shresthashim/suna/releases/latest/download/suna.apk) on your phone. One file works on 32-bit and 64-bit ARM and x86 devices.
2. Open `suna.apk` in **Downloads**. Tap **Install** or, if you already use Suna, **Update**. If Android asks, review the [install permission for your browser or file manager](https://support.google.com/pixelphone/answer/7391672). You can switch it off again after installation. Keep Play Protect enabled.
3. Open **Suna**. Tap **Allow media access**, **Choose a folder** or **Skip for now**. You can stream from **Search → Online** without granting access to your files. If you already granted access, tap **Open library**.
4. Pick a video in **Library → Videos**, tap **Listen** and lock the screen. Return to **Watch** to bring back the picture.

**Updating from 1.3.0 or an earlier GitHub release?** Keep Suna installed. Save a local backup in **Settings → Privacy & backup**, open `suna.apk` and choose **Update**.

Open [**Settings → About Suna → Latest release on GitHub**](docs/screenshots/about.png) to check for a newer APK. This opens the release page only when you ask.

Suna 1.4.0 keeps the GitHub signing key and [upgrade support for both previews](docs/RELEASE.md#updating-from-a-github-preview). If you are coming from 0.1.0, Android adds Internet permission for optional online music. You decide when to turn it on. [Check what a backup includes](docs/ARCHITECTURE.md#portable-library-backup).

<details>
<summary><strong>Check your download or troubleshoot installation</strong></summary>

Download the [checksum file](https://github.com/shresthashim/suna/releases/latest/download/SHA256SUMS) beside `suna.apk`. On Linux, run `sha256sum -c SHA256SUMS`. Both files should come from the [same GitHub release](https://github.com/shresthashim/suna/releases/latest). See [signature verification](docs/RELEASE.md#verify-a-github-download) for the signing certificates.

- **App not installed** — Check for a different Suna installation, a newer version, limited storage or a device policy. Keep your library backup and existing installation until you know why Android refused the update.
- **No songs or videos** — Open **Settings → Media library**, check access and filters, and refresh. On recent Android versions, video and music permissions are separate.
- **An online favorite shows an ID** — Enable online music and tap **Refresh saved titles**. YouTube labels can stay on this device for up to 28 days. Audius titles last for the session. Saving an online favorite keeps a link. To listen offline, [download the song](#save-a-song-to-your-phone) and play the file in **Library → Downloads**.
- **A file won’t play** — Open **File details** to check its tracks. [Compare the tested formats](docs/COMPATIBILITY.md#decode-results). Device decoders vary.

[Release notes](https://github.com/shresthashim/suna/releases/latest) &nbsp; · &nbsp; [Known issues](docs/KNOWN_ISSUES.md) &nbsp; · &nbsp; [Report a problem](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml)

</details>

## Build and install

[![Verify Suna](https://github.com/shresthashim/suna/actions/workflows/verify.yml/badge.svg?branch=main)](https://github.com/shresthashim/suna/actions/workflows/verify.yml?query=branch%3Amain)

[Contributing guide](CONTRIBUTING.md) · [Module map](docs/ARCHITECTURE.md#where-to-make-a-change) · [Build and device checks](tools/README.md#github-actions)

**Android 8.0+** &nbsp; · &nbsp; `com.suna.player` &nbsp; · &nbsp; Kotlin and Jetpack Compose

For a ready-to-install APK, use the [stable GitHub release](https://github.com/shresthashim/suna/releases/latest). The commands below build your own debug APK. See the [release checklist](docs/RELEASE.md) for app signing, update checks and physical device coverage.

Install JDK 21 and the Android SDK. Set `ANDROID_HOME` and put `sdkmanager` and `adb` on your path. The first build downloads the pinned Gradle distribution and dependencies. Suna handles downloads in Kotlin with Media3. The APK includes everything you need to save and play a song.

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

With JDK 21, run `./gradlew :core:test` to check search, lyrics and audio processing without an Android SDK. The full debug check runs both JVM suites, Android lint and the debug APK builds. The connected step needs a dedicated emulator or test device with no prior Suna install. Android's test runner installs and removes the application.

```sh
./gradlew verifyDebug
./gradlew :app:connectedDebugAndroidTest
./gradlew verifyRelease
```

| Output | Path |
| --- | --- |
| Installable debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Unsigned release APK | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| Unsigned Android App Bundle | `app/build/outputs/bundle/release/app-release.aab` |

Gradle leaves release artifacts unsigned. The [GitHub APK uses a dedicated signing key](docs/RELEASE.md#github-apk). Keep all credentials outside the repository and use a separate device or profile for your development build.

The [performance guide](docs/PERFORMANCE.md) covers profile generation and Android Macrobenchmark. The benchmark app uses a separate package. Its test audio and benchmark tools stay out of the installable player.

</details>

## Try the sample library

The [gallery](docs/GALLERY.md) uses original synthetic recordings, album covers and video clips. The app ships without sample tracks. To reproduce the collection, use Python 3 with NumPy and FFmpeg with MP3, AAC and H.264 encoders on a development machine.

```sh
samples="$(mktemp -d)"
python3 tools/make_fixtures.py "$samples"
adb shell mkdir -p /sdcard/Music/SunaTest
adb push "$samples"/* /sdcard/Music/SunaTest/
```

Use **Choose a folder** and select **Music → SunaTest**. Import `Trail.m3u8` from Playlists to hear two songs and a video together. Open **Amber Light → Lyrics** and choose `Amber Light.lrc` to try timed seeking.

## Feedback

[Suggest an improvement](https://github.com/shresthashim/suna/issues/new?template=feature-request.yml) · [Report a security or privacy issue privately](SECURITY.md)

If something goes wrong, [check known issues](docs/KNOWN_ISSUES.md) or [report a problem on GitHub](https://github.com/shresthashim/suna/issues/new?template=bug-report.yml). Find your version in **Settings → About Suna**. Reports are public. Describe the steps and leave private filenames, recordings, logs and backups off the issue.

## Explore the project

[All documentation](docs/README.md) · [Developer tools](tools/README.md) · [Website](docs/WEBSITE.md)

| Start here | What you’ll find |
| --- | --- |
| [Online guide](docs/ONLINE.md) · [Widgets](docs/FEATURES.md#home-screen-widgets) · [Calendar](docs/FEATURES.md#rediscover-your-library) | Language mixes, autoplay, offline saves, file quality, widget sizes and day replay |
| [Feature report](docs/FEATURES.md) · [Product](docs/PRODUCT_SPEC.md) · [Design system](docs/DESIGN_SYSTEM.md) | What works, how to try it, three identity studies and design tokens |
| [Engineering review](docs/ENGINEERING_REVIEW.md) · [Core coverage](docs/ENGINEERING_REVIEW.md#coverage-of-the-kotlin-core) | How Suna restores playback, keeps large edits intact and reuses online results |
| [Architecture](docs/ARCHITECTURE.md) · [Stack](docs/TECH_STACK.md) | Storage, queue ownership, audio processing and Android compatibility |
| [Research](docs/RESEARCH.md) · [Sample library](#try-the-sample-library) · [Versions](gradle/libs.versions.toml) · [Licenses](docs/DEPENDENCIES.md) | Source references, pinned dependencies and license inventory |
| [Android versions](docs/COMPATIBILITY.md) · [Tests](docs/TEST_REPORT.md) · [Performance](docs/PERFORMANCE.md) · [Known issues](docs/KNOWN_ISSUES.md) | Checks on Android, launch and search measurements, and hardware limits |
| [Progress](docs/PROGRESS.md) · [Tasks](docs/TASKS.md) · [Changes](CHANGELOG.md) | Completed work and outstanding release gates |

[![Suna contour mark](brand/suna.svg)](docs/DESIGN_SYSTEM.md)
