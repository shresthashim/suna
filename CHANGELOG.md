# Changes

## 1.4.0 · 2 January 2027

### Made for You and Infinite Discover

- Find **Online** next to Home after enabling it in Search. Compact controls leave more space for songs. The search list can stay visible through a temporary outage.
- Choose a daily mix from your device, YouTube Music or Audius. Each source has its own **Made for You**. Favorites and optional listening history shape the order on your phone.
- Choose from seven moods in Discover. Scroll past the first 24 songs for more results when available.

### Downloads in the background

- Keep saving while you switch apps or lock the screen. Open Downloads in Online to follow progress and manage the queue. Choose Wi-Fi only or enable progress notifications.
- Queue up to 50 songs on Android 10 and later. Pause and restart individual Music saves from the beginning. Interrupted Music entries can return paused when Suna reopens.

### Listening and performance

- Artist names now show their full first letter in [Recently played and Recommended songs](docs/screenshots/recent-cards.webp) and the [Library grid](docs/screenshots/library.webp).
- Swipe the cover or mini-player to change songs. Expand or minimize with a vertical swipe. Follow animated timed lyrics and tap a line to seek.
- The player takes its colors from album art and builds a waveform as supported audio plays. Drag up while seeking for finer control.
- Suna reuses eligible artwork after a restart, reduces hidden playback updates and retries temporary catalog errors. Switch online music off to clear its caches.

[New screens](docs/GALLERY.md#daily-mixes-and-player-controls) · [Download help](docs/ONLINE.md#manage-downloads) · [Test results](docs/TEST_REPORT.md#suna-140-on-github)

## 1.3.0 · 2 January 2027

### Discover music and keep listening

- Open **YouTube Music → Discover** for a mix of Nepali and English songs. Choose up to three of 20 languages and switch between them without repeating searches.
- Find **Recommended songs** on Home even when offline. Suna ranks music on your device using favorites and optional listening history.
- Turn on **Infinite autoplay** in Queue or **Settings → Playback**. At the end of a music queue Suna can add a related song from the same service or your device. Remove the suggestion, add your own song next or use end-of-track sleep to stop.

### Fast Download

- The format picker remembers whether you turn **Fast Download** on or off for eligible Opus and M4A files. It starts off.
- See transfer speed and, for files with a known size, estimated time left. A new full-file request resets the estimate when a split transfer fails. Suna still asks before switching formats.

[See the new screens](docs/GALLERY.md#discover-and-keep-listening) · [Download help](docs/ONLINE.md#download-speed) · [Test results](docs/TEST_REPORT.md#suna-130-on-github)

## 1.2.2 · 1 January 2027

### Save a song after a file request fails

- Opus and M4A start with a single request again. Turn on **Parallel download** for an eligible file if you want to try two requests at once.
- Choose **AAC** when the recording also offers an audio playlist. Suna checks the complete track and saves the original frames as an `.aac` file.
- If the service declines one file, **Try another format** keeps the same song selected. Confirm the new format and destination before Suna saves anything. Sign-in, rate limits and incomplete files have separate messages.
- Fixed an Opus check that could reject a valid file if the search result had an outdated duration.

[Download help](docs/ONLINE.md#if-a-file-is-declined-after-save) · [Android tests](docs/TEST_REPORT.md#download-recovery-on-android) · [Live file checks](docs/TEST_REPORT.md#live-file-requests-and-aac)

## 1.2.1 · 1 January 2027

### Faster YouTube Music downloads

- Tap the same download arrow. Suna can now fetch two parts of an Opus or M4A recording at once. It checks that both parts belong to the same file before saving it.
- If the server cannot supply matching parts, Suna can start over once with a single request. When temporary space is tight, it uses a single request from the start.
- The audio quality and [save locations](docs/ONLINE.md#save-a-file-for-offline-listening) stay the same. [See the timing and file checks](docs/TEST_REPORT.md#download-speed-and-audio-quality).

## 1.2.0 · 1 January 2027

### Save the song you picked

- In **YouTube Music**, tap the download arrow beside a result or open **⋯ → Download audio**. Choose Opus or M4A when both are available. The dialog shows the source bitrate and size when known.
- Keep the original audio quality. Suna puts Opus packets in an `.opus` file, keeps direct M4A files unchanged and joins complete AAC frames for segmented recordings. [See the file checks](docs/TEST_REPORT.md#source-quality-and-live-transfers).
- Use **Save to Music** on Android 10 or later to see the same file in **Music/Suna** and **Library → Downloads**. Choose a folder with Android’s file picker on any supported version.
- Find artist originals in **Audius → Downloads**. YouTube Music download actions now stay on the selected recording.

### Song menu and playback

- Long menus leave room above the sheet. Scroll the actions and drag the handle to dismiss at any point. The song header stays visible when there’s enough height.
- Song rows skip unnecessary redraws as the playhead advances. Fresh [startup and playback profiles](docs/PERFORMANCE.md#suna-120-playback-profiles) cover the updated player.
- A temporary server error can trigger one more request for the same recording and format before a direct download starts writing. If a transfer fails or you cancel it, Suna removes incomplete audio from the destination.

## 1.1.0 · 1 January 2027

### Downloads and search

- Save artist-enabled Audius downloads directly to **Music/Suna** on Android 10 and later, or choose a folder with Android’s file picker. Find device copies in **Library → Downloads**.
- Version 1.1.0 offered a title and artist search on Audius from the online song menu. Version 1.2.0 replaces that action with a direct download for the selected recording.
- See the saved file’s actual audio details, including source bit depth for supported FLAC and PCM WAV recordings.
- Return to an online search tab to pick up where you left off. Suna remembers recent results, loaded pages and scroll position in memory for five minutes. Tap **Refresh** for a fresh search.

### Reliability

- Opening and closing fullscreen video now keeps listener cleanup on the playback thread. An Android 9 navigation test caught the issue.
- Large playlist removals now succeed or roll back together. [Backup restore](docs/ARCHITECTURE.md#portable-library-backup) skips ambiguous recordings and rejects damaged UTF-8 before writing changes.
- Fixed a race when restarting playback or refreshing a widget just after a seek. The [queue and position](docs/ARCHITECTURE.md#restarting-the-playback-service) stay together when a file becomes unavailable.
- Online lyrics now have a second consent check in the catalog. A late result cannot repopulate the lyrics cache after online music is turned off.
- Refreshed the [startup and playback profiles](docs/PERFORMANCE.md#suna-110-playback-profiles) for the current player.
- Contributors can [test the Kotlin core](docs/ENGINEERING_REVIEW.md#coverage-of-the-kotlin-core) with a JDK alone, verify the Gradle wrapper and [run Android, packaging and website checks](tools/README.md#github-actions) on demand.

## 1.0.0 · 31 December 2026

- **Search beyond your library.** Enable online music to use YouTube Music, then switch to Audius whenever you like. Search songs, artists, albums, playlists and video audio. Explore the global charts, paste public links and start a radio mix.
- **Keep one queue.** Mix streams with songs and videos on your phone. Use the same player, volume buttons, media controls and six home screen widgets. Save artist-enabled Audius originals for offline listening.
- **Pick another recording.** Open the public song in YouTube Music or try an Audius search for the same title and artist. Switching tabs alone sends no query.
- **Restart without losing your place.** A paused queue stays paused. Saved YouTube songs keep their labels locally for up to 28 days. Turning online music off removes those labels and keeps favorites and playlist entries.
- **Update in place.** Version code 4 adds a dedicated GitHub signing key with upgrade support for both previous APKs. Keep Suna installed and choose **Update**. To check for a newer APK, open **Settings → About Suna → Latest release on GitHub**. See [installation and verification](docs/RELEASE.md#github-apk).

## 0.2.0-preview.1 · 31 December 2026

### Online music

- Enable online music from Search. Local listening works offline from first launch. The main APK now declares Internet permission.
- Search the public Audius catalog, open shared links, browse weekly genre charts and try Song radio. Save favorites or combine local and online tracks in a playlist.
- Share a public song page through Android. Save artist-enabled original files in Android’s picker and listen from the local library. Look up compatible lyrics on request. YouTube Music searches open outside Suna.
- Follow two lines of timed lyrics in the player or display a video alongside lyrics on wide screens. Local lyrics take priority.

### Music on your phone

- Start **Song radio** from a local track. See why each suggestion fits, skip it, play it next or save the mix. When adding to a playlist, try suggestions from your library.
- In Now playing, open **⋯ → Other versions**. Change only the current queue entry and keep the position when the recordings have similar lengths. Local versions stay local. Online versions come from Audius.
- Revisit **Forgotten favorites** on Home or in Quick mix. Explore listening totals by week, month or year. Enable **Remember songs by day** to replay a day’s recordings for up to 90 days.
- Review M3U, M3U8, CSV and TSV playlists before saving. Choose between same-name files and skip external links, duplicates or missing recordings.

### Home screen widgets

- Choose **Minimal**, **Artwork**, **Vinyl**, **Lyrics**, **Quick mix** or **AMOLED** in Android’s widget picker. Preview each design under **Settings → Home screen widgets**. On supported launchers, add it directly from the gallery.
- Keep several styles on the home screen. They share one queue, including video soundtracks playing in the background.
- Tap the heart on Artwork to change a favorite. Tap the record on Vinyl to play or pause. AMOLED uses white controls on black.
- Follow local timed lyrics, then tap the widget to open the full text. Plain lyrics show an excerpt. Battery Saver pauses line changes.
- Start Daily mix, Favorites, Forgotten favorites or a saved playlist with Quick mix. The source setting applies to all Quick mix widgets. Playing a mix replaces the current queue.

### Updating

This development-signed preview keeps the app ID and raises the version code from 2 to 3. Minimal retains the earlier widget’s Android component. Back up your library before updating and keep your original media separately.

## 0.1.0-preview.1 · 29 December 2026

First GitHub preview for Android 8.0 and newer. The single APK supports ARM and x86 devices in 32-bit and 64-bit configurations. It uses a development certificate and has debugging disabled.

### Listening

- Switch a local video between Watch and Listen. Keep the same Media3 session while the screen is off, or use fullscreen, subtitles and picture-in-picture.
- Retry video with another decoder when the first one fails after startup and Android offers an alternative.
- Keep your fullscreen orientation when unlocking the controls. On large Android 16 and newer displays, turn the device to rotate.
- Create a queue from songs and videos. Move a track by dragging or using the handle menu. Save the displayed order, including shuffle, when the player closes.
- Repeat a passage, set a sleep timer, bookmark a point and seek by tapping a synchronized lyric.
- Adjust nine EQ bands, save presets and choose a headphone profile. Compatible songs support optional crossfade.

### Library

- Discover recordings with Android’s media index or a chosen folder. Filter short or hidden files and manage overlapping locations.
- See why a category is empty and choose more files from the library or playlist picker.
- Search metadata and filenames, edit local labels and classify music videos.
- Keep playlist slots while an SD card is away. Reconnect favorites, bookmarks and other saved details when Android assigns an unchanged file a new media ID and Suna can identify it uniquely.
- Build mixed playlists across search filters. Import or export M3U playlists and restore personal data from a local backup.
- Customize Home, see listening time by day and control history and resume preferences independently.

### Android and design

- Added the **suna.** wordmark, contour icon, original sleeve art, Nepali identity and custom vector controls.
- Added light, dark, AMOLED and adaptive themes, cover-based colors, reduced motion and layouts for wider screens and larger text.
- Added launcher shortcuts, a resizable widget and system media controls.
- On Android 11, keep the full queue inside Suna to avoid a Bluetooth service error when quickly switching recordings.

### Upgrading a development install

Save a local backup before switching installations. A build signed with another key may require a fresh install. See the [preview notes](docs/RELEASE.md#updating-from-a-github-preview).

[Room schema 2](app/schemas/com.suna.player.data.SunaDatabase/2.json) stores shuffle order alongside the original queue. Version 1 installs keep their saved track and position. The first launch creates an order for an existing shuffled queue.

See [feature coverage](docs/FEATURES.md), [verification](docs/TEST_REPORT.md) and [open release checks](docs/RELEASE.md).
