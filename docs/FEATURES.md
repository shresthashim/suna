# Suna 1.4.0 · Feature report

Suna combines local music, video soundtracks, YouTube Music and Audius in one queue. It runs on Android 8.0 and later. The [gallery](GALLERY.md) shows the app on phone and tablet.

## Try the main journey

1. [Install the Suna APK](../README.md#install-on-android), then choose media access or a folder. The [sample library](../README.md#try-the-sample-library) gives you two videos, nine songs and matching test documents.
2. Open **Library → Videos** and play **Sajha (Live Session)**. Tap **Listen**, lock the phone and use Android’s media controls. Unlock and tap **Watch** to return to the same position.
3. Create a playlist, choose a mix of songs and videos, and edit their order. Start a shuffle. In Queue, tap the handle on a later recording and choose **Play next**.
4. Pause and reopen Suna. Check the queue and the last position. You can turn off saved positions and history independently.
5. For a song you don’t have, choose **Search → Online → Enable online music**. Search YouTube Music, then use **⋯ → Play next** to add it without losing the rest of your queue. Switch to Audius to explore another catalog.
6. Open **Online → YouTube Music → Discover** to mix moods and languages. Turn on **Queue → Infinite autoplay** if you want Suna to keep finding songs when the queue ends.

## Home screen widgets

Open **Settings → Home screen widgets**, pick a style and tap **Add**. If your launcher handles placement itself, touch and hold an empty spot on the home screen and choose **Widgets → Suna**. The grid sizes below are starting points. Android launchers can size and group widgets differently.

| Style | Suggested size | Try it |
| --- | :---: | --- |
| **Minimal** | 4 × 1 | See the song and artist. Pause, skip or go back. A narrower strip keeps the main control visible. |
| **Artwork** | 4 × 2 | See a large cover with matching colors. Tap the heart to add or remove a favorite. |
| **Vinyl** | 2 × 2 | Tap the record or its play button to pause and resume. The cover becomes the center label. |
| **Lyrics** | 4 × 2 | Follow local timed lyrics. Tap to open the full text or import a file. Untimed text shows the first line. |
| **Quick mix** | 2 × 2 | Start Daily mix, Favorites, Forgotten favorites or a saved playlist. Choose **Quick mix → Mix source** in the gallery. |
| **AMOLED** | 4 × 1 | Use white transport controls on a pure black strip without cover art. |

Pin several styles at once. They all control one player, including when you listen to a video with the screen off. Placing or resizing a widget never starts music. Quick mix uses one source setting for all its pins. Tapping an available mix replaces the queue. If the collection is empty, tap to choose another source.

To try Lyrics, play a song and load a matching LRC file in **Lyrics**. Timed lines advance with playback when the screen is awake and unlocked. Battery Saver pauses line changes. The launcher displays widget text and artwork, so choose what you want visible there.

## Library and listening

| Area | Available in the app | Evidence and limits |
| --- | --- | --- |
| Access | Android media permissions, selected videos, local document trees, refresh and per-volume indexing | [Permission changes](TEST_REPORT.md#permissions-document-selection-and-storage-recovery) and [selected videos](TEST_REPORT.md#selected-videos-and-private-listening-on-android-14). Android and the provider decide which folders are visible. |
| Discovery | Albums, artists, genres, folders, music videos, favorites, history and playlists. Grid or list, sorting, multi-select and local search with recent queries and typo matching | [Library on a wide screen](GALLERY.md#a-wider-library) and [large collection checks](PERFORMANCE.md#runtime-pass). A missing tag can limit grouping. |
| Organization | Exclude folders, set a minimum duration, show hidden files, review duplicates, favorite artists or albums and change the title, album or artist | [Changes and duplicate handling](TEST_REPORT.md#folder-only-changes-and-private-listening). Edits stay inside Suna. |
| Home | Resume, new additions, recent and frequent plays, In rotation, Rediscover, Forgotten favorites, daily mix, unplayed files and long listens | [Home selection rules](../app/src/main/java/com/suna/player/ui/Home.kt) use local tags and plays. Hide individual shelves in Appearance. |
| Playlists | Mixed recordings, search while adding, drag or tap to reorder, custom covers, batch actions, M3U, M3U8, CSV and TSV import review and UTF-8 M3U8 export | [Playlist editing](TEST_REPORT.md#mixed-playlist-editing). [Unavailable members keep their positions](GALLERY.md#a-drive-comes-back). Playlist imports only resolve local matches. |
| Queue | Seek, skip, repeat, shuffle, artist-aware shuffle, next, append, remove, move and save as playlist | [Order and restart checks](TEST_REPORT.md#play-next-during-shuffle). Multiple occurrences of one file stay distinct. |
| Infinite autoplay | Optional in Queue and Settings → Playback. Prepare one new song as the final one plays. Keep local playback on the device and online playback on the same service. | [Controls and limits](ONLINE.md#infinite-autoplay). Repeat, A–B loop, end-of-track sleep and manual choices take priority. |
| Video listening | Watch and Listen, default listening mode, thumbnail, manual music video classification, background and screen-off playback | [Playback review](TEST_REPORT.md#usability-review--playback). A video needs a playable audio track for Listen. |
| Video controls | Fullscreen, phone rotation, controls lock, aspect ratios, brightness, volume and seek gestures, PiP, audio tracks and captions | [Surface and caption checks](TEST_REPORT.md#surface-transitions-and-captions). External SRT, VTT, SSA or ASS captions apply to the session. PiP needs system support. |
| Session | One Media3 service, notification, system controls, focus handling, noisy-output pause and interruption preference | [Interruption tests](TEST_REPORT.md#power-interruptions-and-output). The emulator exercised a simulated call. Test real headsets and calls on hardware. |
| [Now Playing](ONLINE.md#player-gestures) | Artwork colors, swipe gestures, live waveform, fine seeking, animated timed lyrics and a swipeable mini-player | [Player controls](ONLINE.md#player-gestures) |
| Listening tools | A–B loop, bookmarks, sleep by time or end of track, optional sleep fade, embedded text, plain lyrics and synchronized LRC | [Lyrics and sound controls](GALLERY.md#listen-your-way). Available tags depend on the file and extractor. |

## Rediscover your library

- Open **Home → Made for You** for your daily device mix, or choose a service under **Online → Made for You**. Save your blend as a playlist. [How daily mixes work](ONLINE.md#made-for-you).
- Open **Home → Recommended songs** for device music, including music videos. Favorites, artist and genre variety shape the selection. Suna uses past plays only when history is enabled. Change the Home sections to hide the shelf.
- Choose **Song radio** from a recording’s menu. Suna shows up to 25 suggestions from this device. Skip any you don’t want. Play the mix with the original song, insert suggestions next or save a playlist. In a playlist, tap **+** to see recommendations with a reason beside each recording.
- While playing, choose **⋯ → Other versions**. Match a title and artist across live sessions, acoustic recordings and edits. A replacement within two seconds of the original duration can keep your position. Everything else starts at the beginning. Your saved playlist stays unchanged.
- Open **Playlists → Import playlist**. Review paths in an M3U or M3U8 file, or choose a CSV or TSV with title and artist columns. Resolve a same-name file, choose a different local recording or skip a row. Only available unique matches are saved in file order. Links in an imported file never start a request.
- On Home, open **Listening stats** for the week, calendar, year and all-time views. For replay, enable **Remember songs by day** under **Settings → Privacy & backup** or in the calendar. When enabled, tap a date and choose **Play this day** or **Save playlist**. Recordings are ordered by time spent listening. Only future plays get details. The rolling window includes today and the previous 89 calendar days.
- **Forgotten favorites** brings back favorites last heard at least 90 days ago. The feature uses existing play history and works without day replay. Turn off **Remember history** to pause tracking. **Clear history** removes play counts, daily totals, song details and recent searches.

## Sound and personalization

| Area | Available in the app | Evidence and limits |
| --- | --- | --- |
| Sound | Nine bands, bass, treble, preamp, loudness, balance, stereo width, normalization, ReplayGain, saved presets, headphone profile and level display | [Audio path](ARCHITECTURE.md#audio). The PCM processor handles compatible mono and stereo streams. Metering uses decoded samples. |
| Transitions | Gapless playback where supported, fades, one to four seconds of optional song overlap, speed and pitch | [Transition tests](TEST_REPORT.md#overlap-and-audio-capability). Overlap needs compatible streams, normal speed and pitch and sufficient duration. See the [other conditions](ARCHITECTURE.md#song-transitions). |
| Output | Android output routing, route-aware headphone settings, system spatial audio where available and legacy virtualization | [Output behavior](ARCHITECTURE.md#spatial-output). The device, its codecs and the route determine spatial and high-resolution output. |
| Formats | Audio and video through Media3 and Android decoders, track inspection in File details | [Sixteen samples across Android versions](COMPATIBILITY.md). Codec support varies even among files with the same extension. |
| Statistics | Week, month, year and all-time totals, streaks, play counts, history and optional day replay | [Calendar and playlist views](GALLERY.md#search-rediscover-and-replay). Day replay has a 90-day window. History and position saving have independent switches. |
| Appearance | Dark, AMOLED, light and adaptive themes, accent choice, cover colors, haptics and motion settings | [Design system](DESIGN_SYSTEM.md). The interface is in English. Local titles can use Devanagari and other scripts supported by the device. |
| Controls | Full player, mini player, swipe gestures, six home screen widgets, launcher shortcuts, screen reader actions and adjustable text | [Widgets](#home-screen-widgets) and [large text](GALLERY.md#small-screens-and-larger-text). Adaptive layouts respond to window size. Check actual foldable hinges, switches and TalkBack on hardware. |
| Updates | Check the installed version and open the latest GitHub release from **Settings → About Suna** | Suna hands the link to Android only when you tap. Choose **Update** to keep your data. [Signing and installation](RELEASE.md#github-apk) |
| Data | User-selected local backup, transactional restore and history clearing | [Backup contents](ARCHITECTURE.md#portable-library-backup). JSON exports can contain private details. Keep them in a trusted location. Audio, video and cover files stay separate. |

## Online music

Enable **Search → Online** to listen without granting access to local media. A dedicated **Online** tab appears once enabled. See [online music and privacy](ONLINE.md) for the request boundaries and service limits.

| Action | Result |
| --- | --- |
| Search YouTube Music or Audius | Play a song in Suna, control it from the lock screen, seek, queue and use your phone’s volume buttons. Search stays on the service you choose. |
| Return to a search tab | Recover results, pages and scroll position for five minutes. Tap **Refresh** to check again or clear the search to discard recent results. |
| Paste a public link | Open supported song, artist, album and playlist links in the matching catalog. |
| [Discover by language](ONLINE.md#discover-songs-by-language) | Choose one to three of 20 languages, filter by seven moods and keep scrolling for new songs. Ranking runs on the phone. |
| Browse a chart or choose Song radio | Explore global charts, weekly Audius genres or songs related to the one you chose. Play, shuffle, queue or save the selection. |
| Find a public playlist | Check the available count, review the order and save a personal copy of the track references. Add local music or video later. |
| Download a YouTube Music song | Tap the arrow beside the recording or **⋯ → Download audio**. Choose Opus, M4A or AAC when offered. Use **Save to Music** on Android 10 and later, or pick a folder. [Fast Download](ONLINE.md#download-speed) remembers your choice for eligible files. Speed appears during transfers, with time left when the total is known. |
| Recover after a declined file | [Try another format](ONLINE.md#if-a-file-is-declined-after-save) keeps your selected song. Confirm a new save in AAC when available. |
| [Manage saves](ONLINE.md#manage-downloads) | Run downloads in the background, check their progress, choose Wi-Fi only and retry interrupted files. Queue multiple songs to Music on Android 10 or later. |
| Save an Audius original | Open the **Audius** tab. Its **Downloads** filter and download arrow show recordings the artist makes available. |
| Listen with online music off | Open **Library → Downloads** for files in `Music/Suna`. Other locations are accessible through Android’s Files app. |
| Reach the last song action | Scroll the actions below the song header. Pull down on the handle to close the menu from any scroll position. |
| Share song link | Choose an Android app and send the public YouTube Music or Audius page. The stream address stays private. |
| Open Lyrics on a stream | Request a close LRCLIB match, or load local text. Imported words take priority. |
| Try another player or service | Open a song in YouTube Music or choose **Try Audius** after a playback error to look up its title and artist. |

## Release and compatibility

- [Build verification](TEST_REPORT.md), [performance measurements](PERFORMANCE.md), [dependency inventory](DEPENDENCIES.md) and the [release checklist](RELEASE.md) cover different parts of the handoff.
- The Android manifest includes Internet access for optional online features, network state for Wi-Fi only and a data sync service for downloads. Progress notifications are optional on Android 13 and up. There is no microphone access, Suna account, advertising SDK or analytics SDK. Choose local storage when exporting.
- **Android Auto is outside this build.** The playback service is private. There is no browse service for a car host.
- The [GitHub APK](RELEASE.md#github-apk) uses a dedicated signing key with upgrade support for the original previews. Store review, name clearance and [physical device checks](KNOWN_ISSUES.md) remain separate.
