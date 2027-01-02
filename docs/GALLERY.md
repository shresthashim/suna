# Inside Suna

The images show the running app on Android emulators. Captures use Android 15 unless a section names another version. [Generate the same local collection](../README.md#try-the-sample-library) on a test device. Tap any capture for its original dimensions.

## Daily mixes and player controls

These [Android 14 screens](https://github.com/shresthashim/suna/actions/runs/53272433676) use fictional titles, original artwork and synthetic test audio. After enabling **Search → Online**, you can open **Online** from the main navigation bar. Tap **Made for You** on Home or in the selected service.

| [Online](screenshots/online-nav.png) | [Today on your phone](screenshots/made-for-you.png) | [Today on YouTube Music](screenshots/daily-online.png) |
| :---: | :---: | :---: |
| ![Online tab with both service names and the download manager](screenshots/online-nav.png) | ![Your blend, On repeat and Deep cuts](screenshots/made-for-you.png) | ![Today’s mix with individual download arrows](screenshots/daily-online.png) |

Drag up while seeking to slow the playhead. In **Lyrics**, tap a timed line to jump to it. The [player controls](ONLINE.md#player-gestures) include touch and accessibility actions.

| [Cover colors and waveform](screenshots/waveform.png) | [Follow the current line](screenshots/lyrics.png) | [Work in the background](screenshots/downloads.png) |
| :---: | :---: | :---: |
| ![Player controls tinted to match the embedded mountain cover](screenshots/waveform.png) | ![The current timed lyric in orange](screenshots/lyrics.png) | ![Downloads with an active song, a queued song and Wi-Fi preference](screenshots/downloads.png) |

## Discover and keep listening

Open **Online → YouTube Music → Discover**. Your [language mix](ONLINE.md#discover-songs-by-language) starts with Nepali and English. Tap **Languages** to change it, then use **For you** or an individual tab. For music already on your phone, go to **Home → Recommended songs**.

| [Play the mix](screenshots/discover.png) | [Choose up to three languages](screenshots/languages.png) | [Continue the queue](screenshots/autoplay.png) |
| :---: | :---: | :---: |
| ![Discover showing a mix of Nepali and English songs](screenshots/discover.png) | ![Nepali, English and Hindi selected in the language picker](screenshots/languages.png) | ![Infinite autoplay on, with Morning Rain marked Autoplay](screenshots/autoplay.png) |

The [Android 14 run](https://github.com/shresthashim/suna/actions/runs/53272433676) used generated audio and fictional titles. In **Queue**, the row below Amber Light shows the song Suna has lined up. Remove that row to stop after the current song. [More autoplay controls](ONLINE.md#infinite-autoplay)

Choose a [mood](screenshots/mood.png), then [scroll beyond the first 24 songs](screenshots/more-songs.png) for more recommendations. While a new daily mix loads, [placeholders](screenshots/daily-loading.png) mark the space where the songs will appear.

## Search and save to your phone

The [Android 14 tests](https://github.com/shresthashim/suna/actions/runs/53272433676) captured Suna with fictional titles and generated audio. Start in **Online → YouTube Music**. The arrow beside a result and the first action in its song menu open the same format picker. The menu leaves part of the screen visible above it, even with a long list of actions.

| [Find a recording](screenshots/online-search.png) | [Open the song menu](screenshots/track-menu.png) |
| :---: | :---: |
| ![YouTube Music results with orange download arrows](screenshots/online-search.png) | ![The Download audio action directly under the song title and handle](screenshots/track-menu.png) |

| [Choose Opus, M4A or AAC](screenshots/youtube-offer.png) | [Play the local copy](screenshots/youtube-saved.png) |
| :---: | :---: |
| ![Opus selected at 128 kbps with Save to Music and Choose location](screenshots/youtube-offer.png) | ![The saved Opus file shows 48 kHz stereo audio and Play now](screenshots/youtube-saved.png) |

Choose **Run in background** to close the progress dialog and keep saving. Open the [download manager](ONLINE.md#manage-downloads) with the arrow at the top of Online.

**Fast Download** starts off. Suna remembers your choice for eligible Opus and M4A files. The [transfer screen](ONLINE.md#download-speed) shows the measured speed and, when the size is known, the estimated time left. The rate below comes from a simulated transfer.

| [Turn on Fast Download](screenshots/fast-offer.png) | [Follow the transfer](screenshots/download-progress.png) |
| :---: | :---: |
| ![Fast Download on for an M4A recording](screenshots/fast-offer.png) | ![Current transfer speed, estimated time left and the Run in background button](screenshots/download-progress.png) |

If the service declines the file, [try AAC](ONLINE.md#if-a-file-is-declined-after-save) when offered and confirm the new save.

| [Check the transfer setting](screenshots/m4a-offer.png) | [Choose another format](screenshots/recover-opus-retry.png) | [Play the AAC file](screenshots/recover-m4a-saved.png) |
| :---: | :---: | :---: |
| ![M4A selected with Fast Download off](screenshots/m4a-offer.png) | ![Try another format with AAC selected after an Opus refusal](screenshots/recover-opus-retry.png) | ![Saved AAC file in Music/Suna with Play now available](screenshots/recover-m4a-saved.png) |

Inside the **Audius** tab, the **Downloads** filter shows artist-enabled originals. Both catalogs can save to [Music/Suna](ONLINE.md#save-a-file-for-offline-listening).

| [Save an Audius original](screenshots/download-offer.png) | [Check the file](screenshots/download-saved.png) |
| :---: | :---: |
| ![Choose a destination for an Audius WAV](screenshots/download-offer.png) | ![A saved WAV in Music/Suna with 16-bit, 48 kHz stereo audio](screenshots/download-saved.png) |

## Search, rediscover and replay

The [online welcome](screenshots/online-welcome.png) and catalog entry point are Android 14 captures before a search. The radio, calendar and lyrics screens below use a synthetic collection on Android 12.

| [Online music](screenshots/online-nav.png) | [Song radio on this device](screenshots/local-radio.png) | [Play a day](screenshots/calendar.png) |
| :---: | :---: | :---: |
| ![YouTube Music and Audius tabs with Discover and a global chart](screenshots/online-nav.png) | ![Four recommendations with artist and genre matches](screenshots/local-radio.png) | ![December heat map with December 16 selected and Play this day](screenshots/calendar.png) |

**Other versions** explains whether the current position will carry over. **Suggested for this mix** shows what the suggestions have in common with a playlist. Neither screen starts playback as you browse.

| [Other versions](screenshots/other-versions.png) | [Playlist suggestions](screenshots/playlist-suggestions.png) |
| :---: | :---: |
| <img src="screenshots/other-versions.png" alt="The acoustic version of Amber Light can keep the current position" width="260"> | <img src="screenshots/playlist-suggestions.png" alt="Listening suggestions grouped above the rest of the library" width="260"> |

| [Portrait with lyrics](screenshots/lyrics-player.png) | [The same recording at 160% text](screenshots/lyrics-large.png) |
| :---: | :---: |
| <img src="screenshots/lyrics-player.png" width="260" alt="Amber Light Acoustic with two live lyric lines and output controls"> | <img src="screenshots/lyrics-large.png" width="260" alt="A smaller cover allows the full two-line title and larger lyric text to fit"> |

Turn a phone sideways while watching a video with timed lyrics to see the recording and text together. The highlight follows the same playback clock as the transport controls.

[![Sajha playing next to three lines of local lyrics in landscape](screenshots/video-lyrics.png)](screenshots/video-lyrics.png)

## Six home screen widgets

Both captures show the signed Suna 1.0.0 APK on Android 14. On the left, **Quick mix → Mix source** selects a playlist called **Sunrise**. On the right, tapping its widget started **Amber Light** while the phone was in airplane mode. All six widgets share the same player.

The right capture uses a separate Android widget host. Your launcher determines the spacing, grid and resize limits.

| [Choose a style](screenshots/widget-gallery.png) | [Six widgets, one player](screenshots/widgets.png) |
| :---: | :---: |
| <img src="screenshots/widget-gallery.png" alt="Quick mix set to play the Sunrise playlist" width="280"> | <img src="screenshots/widgets.png" alt="Minimal, Artwork, Vinyl, Quick mix, Lyrics and AMOLED controlling Amber Light" width="280"> |

See the [widget actions and sizes](FEATURES.md#home-screen-widgets), [update checks](TEST_REPORT.md#suna-100-on-github) and [launcher checks](TEST_REPORT.md#home-screen-widgets-on-android-12).

## Start with your files

The [Android 14 gallery run](https://github.com/shresthashim/suna/actions/runs/53272789621) opened the sample collection in airplane mode. [Recently played and Recommended songs](screenshots/recent-cards.webp) show complete artist names below the rounded covers. Check the first letters of Juniper, Mira and Anil in the Library grid. The [isolated song card](screenshots/song-card.png) shows the smaller size used on Home.

| [Choose access](screenshots/welcome.webp) | [Home](screenshots/home.webp) | [Library grid](screenshots/library.webp) |
| --- | --- | --- |
| ![Welcome with a persimmon sun behind the mountains and separate access choices](screenshots/welcome.webp) | ![Home featuring साँझ alongside other local recordings](screenshots/home.webp) | ![Cover grid with audio, video and category filters](screenshots/library.webp) |

## Choose what to share

On Android 13 you can give Suna access to songs and leave videos private. To add them later, go to **Library → Videos → Manage library**. Pick a folder or change **Media access**. Here, **After Rain** stays paused while both videos appear.

| [Audio only](screenshots/video-access.webp) | [Library settings](screenshots/manage-library.webp) | [Access restored](screenshots/access-restored.webp) |
| --- | --- | --- |
| ![Videos explains that access is off and offers Manage library](screenshots/video-access.webp) | ![Media access shows Audio, with Choose a folder below](screenshots/manage-library.webp) | ![Cloud Atlas and Sajha appear in the Videos tab with After Rain still paused](screenshots/access-restored.webp) |

## Watch a recording, then put the screen away

[Play the nine-second screen recording](screenshots/watch-listen.gif) to see how the picture changes while the clock keeps going.

| [Watch at 0:16](screenshots/watch.webp) | [Listen at 0:17](screenshots/listen.webp) | [A song at 0:42](screenshots/now-playing.webp) |
| --- | --- | --- |
| ![The video preview for Sajha](screenshots/watch.webp) | ![Sajha in audio-only mode with a square thumbnail](screenshots/listen.webp) | ![Amber Light playing with artwork colors and a saved favorite](screenshots/now-playing.webp) |

[![Landscape playback with seek, subtitle, speed, rotation and PiP controls](screenshots/fullscreen.webp)](screenshots/fullscreen.webp)

## Make a collection

| [Search](screenshots/search.webp) | [Mixed playlist](screenshots/playlist.webp) | [Queue](screenshots/queue.webp) |
| --- | --- | --- |
| ![Local artist search returning two songs and a video](screenshots/search.webp) | ![Night Drive playlist with eleven recordings](screenshots/playlist.webp) | ![The current song highlighted next to reorder handles](screenshots/queue.webp) |

Open a playlist and tap **+**. Selections stay checked while you search or switch filters. Use the handle to the left of the count to edit the order. Drag a recording or tap its handle to choose a position. The current queue stays separate.

| [Choose recordings](screenshots/playlist-add.webp) | [Move a video](screenshots/playlist-order.webp) | [Updated order](screenshots/playlist-edited.webp) |
| --- | --- | --- |
| ![Three songs selected for Evening Ride](screenshots/playlist-add.webp) | ![Move down and Move to end actions on Sajha](screenshots/playlist-order.webp) | ![Cloud Atlas now first, with the current song still playing](screenshots/playlist-edited.webp) |

## A drive comes back

The same playlist under three different access conditions. **After Rain** and the video **Sajha** live on the phone. **Trail Card** is an extra synthetic MP3 on a [virtual SD card](TEST_REPORT.md#removable-storage). Reconnecting the card restores it to the middle of the playlist.

| [Files unavailable](screenshots/playlist-unavailable.webp) | [Phone only](screenshots/playlist-partial.webp) | [Drive reconnected](screenshots/playlist-restored.webp) |
| --- | --- | --- |
| ![Mountain Walk stays saved with a link to manage access](screenshots/playlist-unavailable.webp) | ![Two of three recordings available in Mountain Walk](screenshots/playlist-partial.webp) | ![Trail Card returns between After Rain and Sajha](screenshots/playlist-restored.webp) |

## Listen your way

| [Synced lyrics](screenshots/lyrics.webp) | [Sound controls](screenshots/equalizer.webp) | [Settings](screenshots/settings.webp) |
| --- | --- | --- |
| ![Active line in an imported local LRC file](screenshots/lyrics.webp) | ![Acoustic preset with scrollable frequency bands](screenshots/equalizer.webp) | ![Settings for media, playback, privacy and gestures](screenshots/settings.webp) |

| [File details](screenshots/file-details.webp) | [Appearance](screenshots/appearance.webp) | [Artist](screenshots/artist.webp) |
| --- | --- | --- |
| ![The H.264, AAC and English text tracks in Sajha while the mini player plays Amber Light](screenshots/file-details.webp) | ![Light theme with Fern accent and accessibility options](screenshots/appearance.webp) | ![Mira artist collection in the light theme](screenshots/artist.webp) |

## A wider library

[![Tablet Home with a record sleeve beside recent additions and two shelves below](screenshots/tablet-home.webp)](screenshots/tablet-home.webp)

| [Two-column library](screenshots/tablet-library.webp) | [Split player](screenshots/tablet-player.webp) |
| --- | --- |
| ![All eleven recordings and a persistent mini player](screenshots/tablet-library.webp) | ![Northbound with the sleeve on the left and playback controls on the right](screenshots/tablet-player.webp) |

## Small screens and larger text

| [Welcome · 160%](screenshots/large-welcome.webp) | [Video · 200%](screenshots/large-player.webp) | [Listening stats · 160%](screenshots/large-stats.webp) |
| --- | --- | --- |
| ![Welcome with separate artwork and text](screenshots/large-welcome.webp) | ![Listen, Watch and the track menu still visible at double text size](screenshots/large-player.webp) | ![Seven horizontal bars with full day and time labels](screenshots/large-stats.webp) |

On Android 13 in landscape at 200% text size, the artwork makes room for **Manage library** and **Choose lyrics**.

| [Missing audio access](screenshots/large-picker.webp) | [Missing lyrics](screenshots/large-lyrics.webp) |
| --- | --- |
| ![Riverside song picker explaining how to change access](screenshots/large-picker.webp) | ![Cloud Atlas with space for instructions and the Choose lyrics button](screenshots/large-lyrics.webp) |

## Quick controls

| [Move a track](screenshots/queue-move.webp) | [Track activity](screenshots/statistics.webp) | [Android widget](screenshots/widget.webp) |
| --- | --- | --- |
| ![Queue menu offering move, play next and jump to either end](screenshots/queue-move.webp) | ![Listening time and most played songs](screenshots/statistics.webp) | ![Resizable Suna widget on the Android launcher](screenshots/widget.webp) |

Phone captures use a 900 × 1950 display at 360 dpi, rotated for fullscreen playback. The narrow layout uses 720 × 1480 at 360 dpi and the tablet layout uses 1760 × 1280 at 280 dpi. The captures were encoded as WebP. [Verification notes](TEST_REPORT.md) describe what was exercised on this device.
