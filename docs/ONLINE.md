# Online music

Suna starts offline. [See the welcome screen](screenshots/online-welcome.png). Tap **Skip for now** on the welcome screen if you only want to stream. Go to **Search → Online → Enable online music**. **YouTube Music** opens first. Once enabled, **Online** is a main navigation tab. The download arrow beside the two service names opens the manager. Switch to **Audius** to explore its catalog or find artist-enabled downloads. Both services use the same player, favorites, playlists, sleep timer, queue and home screen widgets. Your mobile carrier may charge for data.

## Find a recording

1. Select a service, choose a category and submit a title or artist. Typing alone sends no search. **Load more** fetches another page when available.
2. Tap a song to play it, or open **⋯** to play it next, add it to your queue, save it to a playlist or explore **Song radio**. The heart keeps a link under **Online favorites**. A shared link includes a public song address.
3. Open an artist or playlist. YouTube Music also has albums, singles, video audio and global charts. Audius offers weekly charts by genre. Check the loaded tracks, then play, shuffle, queue or save a named copy. A copy contains up to 120 unique songs and stays independent of later edits by the curator. Large lists may be partial.
4. To change a recording, open **⋯ → Other versions** on the playing song. Suna searches its original service for similar titles by the same artist. Check the playhead when changing versions. The search for a local song stays on your phone.

You can paste a public YouTube, YouTube Music or Audius song or playlist URL into Online search. Suna recognizes short YouTube links, supported channel links and Audius album links. An accepted link selects its own service. Only the public identifier or path is used. Tracking parameters are discarded.

Switch from **Songs** to **Albums** and back to return to the same list and scroll position. Suna reuses results for five minutes when the service, category and search text match. **Refresh** checks again immediately. If a service is slow, Suna can keep a matching result list on screen during a refresh for up to 30 minutes from the original search. A temporary connection or server problem gets one automatic retry. The clear button removes recent results, as does turning online music off. Searches stay in memory and disappear when the app process ends.

## Made for You

| Open | What you’ll hear |
| --- | --- |
| **Home → Made for You** | Device music and music videos, including library downloads. Works offline. |
| **Online → YouTube Music → Made for You** | Songs you know on YouTube Music mixed with fresh results for your selected languages. |
| **Online → Audius → Made for You** | Your Audius selections and songs from its trending chart. |

**Your blend** includes up to 30 songs. With enough familiar and less familiar music, **On repeat** and **Deep cuts** each offer up to 24 songs. Tap **Save playlist** to keep today’s selection. An online playlist stores links. Use **Download** to save eligible files separately.

The mix changes with the date, your selections and what’s available. Favorites and artist matches help shape it. When **Remember history** is on, play counts and recent plays also help distinguish familiar songs. Suna ranks everything on the phone. Opening the online mix requests public candidates from that service only. Opening the local mix never sends a request.

## Discover songs by language

Open **Online → YouTube Music → Discover** or tap **Discover** on Home. Your first mix includes **Nepali** and **English**. Tap **Languages**, choose one to three languages and tap **Apply**. Suna remembers the selection. The picker includes 20 languages, with names such as नेपाली, हिन्दी, বাংলা and 한국어 alongside English labels.

- **For you** alternates languages and artists. Tap a language to hear just those results. Switching between loaded results uses no extra search requests.
- Choose **Chill**, **Workout**, **Focus**, **Romantic**, **Travel**, **Party** or **Sleep**. Each mood uses the selected languages. For example, Chill with Nepali asks for “Nepali chill songs”. **All moods** restores the general mix.
- **Play all** starts the loaded mix. The icons beside it shuffle, add it to the queue, save it as a playlist or, on Android 10 and up, queue files for download. A song’s own arrow opens its format picker.
- **Infinite Discover** adds songs when you approach the end. **Load more songs** also works by tap. Suna keeps your place, skips repeats and stops when the service has no fresh page. The mix keeps a recent window of results to limit memory use.
- **Refresh** checks all your languages again. If one search fails, **Try again** checks only the missing results. Other languages stay available.

### Where recommended songs come from

| Where you listen | Where Suna finds the music |
| --- | --- |
| **Home → Recommended songs** | Accessible songs and music videos on your device, including indexed downloads. This works offline. |
| **YouTube Music → Discover** | YouTube Music search results. You can play these songs without having them on your phone. |
| **Infinite autoplay** | Music from the same source as the last song in your queue. A downloaded file played from the library counts as device music. |

For a Nepali mix, tap **Nepali** to hear just those results. To make Nepali your only saved choice, leave **नेपाली** selected in **Languages**, clear the other selections and tap **Apply**.

With Nepali, English and Hindi selected, Suna asks YouTube Music for “Nepali songs”, “English pop hits” and “Hindi songs”. Each search has its own five-minute cache. Suna keeps results between 30 seconds and 15 minutes long. A bilingual recording or a song in another language can appear because [the searches](../app/src/main/java/com/suna/player/online/LanguageMix.kt) rely on catalog matches.

Suna builds **For you** on your phone. It uses your YouTube Music favorites in Suna and, if history is on, your plays from that service. It favors unfamiliar songs by artists you like, removes duplicates and alternates languages for the first 24 songs and subsequent pages. The order can change daily. In [one three-language test](TEST_REPORT.md#live-music-and-file-checks), each search contributed eight songs.

Home [ranks your device music](../app/src/main/java/com/suna/player/data/Recommendations.kt) using artist and genre matches. Suna keeps the two sets of preferences separate. Your Google account and YouTube watch history play no part. [What leaves the phone](#what-leaves-the-phone)

## Infinite autoplay

Turn on **Infinite autoplay** in **Queue** or **Settings → Playback**. The setting starts off. While the last song plays, Suna prepares one suggestion. The queue marks it **Autoplay**. Use **Play next** to put your own song first. Removing the suggestion stops the extension for that song. Turning the switch off lets the current track finish.

Device music continues with accessible songs or music videos on the phone. A stream continues with related music from the same service and uses data. For example, Suna asks YouTube Music for songs related to the current recording’s ID. It tries to avoid the last 24 queue entries. Autoplay can lead to a different language even when you start in a Nepali mix.

A regular video does not start a music mix. Repeat, A–B loops and **End of track** take priority. A timed sleep stops playback at its deadline. If a service is unavailable or there’s no other song, the queue ends normally.

## When playback is unavailable

Suna plays public streams. If a song appears in search but won’t play, here are your options.

- Tap **Open YouTube Music** to open the recording in a compatible app or browser.
- **Try Audius** searches Audius for the online title and artist when known. Check the recording before playing it. The queue stays in place while you browse. There is no automatic search on another service.
- A queue may skip an unavailable recording. A connection error pauses playback so you can retry after reconnecting. Your device library works without either service.

## Save a file for offline listening

### YouTube Music

1. Open **Online** and search for a song. Tap the download arrow next to the recording or choose **⋯ → Download audio**. The menu keeps the song title in view while you scroll. Drag the handle down to close it.
2. Check the title and artist. Choose **Opus**, **M4A** or **AAC** from the formats shown. Suna displays the bitrate and size when supplied. Switching formats updates the estimate without starting a download.
3. On Android 10 and later, tap **Save to Music** for `Music/Suna`. Use **Choose location** on any supported version to open the Android file picker.
4. Tap **Run in background** to close the progress dialog. You can leave Suna. **Cancel** stops the current save. The limit is 256 MiB per file. For long recordings, Suna offers the highest bitrate in each format that fits.
5. Review the saved file and tap **Play now** when it appears in your library. Files in `Music/Suna` appear under **Library → Downloads** and play even with online music off. [See the screens](GALLERY.md#search-and-save-to-your-phone).

Suna keeps the supplied audio quality. It prefers Opus at 96 kbps or higher when available and saves the unchanged packets in an `.opus` file. Choose **M4A** for compatibility with more players. A direct M4A keeps its original bytes. **AAC** uses a separate audio playlist for the same recording. Suna checks the playlist, joins complete audio frames into an `.aac` file and checks the duration. The final size appears after saving.

### Manage downloads

Open **Online** and tap the download arrow in the top bar. Its badge counts pending songs. The list shows the active file, upcoming saves, paused entries and recent results. Use **Show download progress** to allow Android notifications. You can open the list from a progress notification or cancel the active song there. Saving works without notification permission.

- On Android 10 or later, tap **Download** on a loaded playlist, album, chart or online daily mix, or the **Download mix** arrow in Discover. Review the number of songs before confirming. Suna checks the best available format for each and saves up to 50 pending songs, one file at a time. Availability can change. A failed song leaves the next one free to start.
- **Download on Wi-Fi only** applies to file saves. Search, artwork, playback and checking the format picker can still use mobile data. If a Music save loses Wi-Fi, open Downloads on Wi-Fi to restart it. Check this setting before a large batch.
- Pause or cancel a pending Music save with the controls by its title. **Restart** begins that file again from the start. If Android stops the app, pending Music entries can return paused. A file chosen through Android’s picker needs a fresh destination after an interruption.
- Tap the information icon on a completed entry to see the file details. **Clear history** removes recent entries from this view. Files stay on your device. **Library → Downloads** lists indexed files saved in `Music/Suna`.

### If a file is declined after Save

The service can list a format, then decline the file request (403). If **Try another format** appears, check the new selection. Try **AAC** when offered, then tap **Save to Music** again or choose a new location. You can also pick AAC from the start. Some recordings have no alternative.

Suna waits for your confirmation and keeps the same song. A sign-in requirement or a rate limit ends the attempt. Changing folders won’t resolve a declined request. [See the recovery screen](GALLERY.md#search-and-save-to-your-phone).

### Download speed

Turn on **Fast Download** in the format picker for eligible Opus and M4A files. It starts off. Suna remembers your choice, including when you turn it off. The switch appears for files with a known size of at least 256 KiB. Other files use their usual transfer method and keep your preference for next time.

Watch the transfer speed below the progress bar. Suna estimates the time left once enough data arrives and the size is known. An AAC playlist can show a speed without a countdown. Speed depends on the source and your connection. If space is tight or the server cannot provide matching parts, Suna can use one request automatically.

The progress indicator can restart once if a server cannot deliver matching parts or reports a temporary error. A restart can use extra data. Suna checks the same recording and format again before it saves anything. Opening the song menu never submits a search. [Compare the same file with Fast Download on and off](TEST_REPORT.md#live-music-and-file-checks).

### Audius

Choose **Online → Audius → Downloads** and enter a title or artist. An arrow appears beside eligible recordings in Audius. Tap it or use **⋯ → Download original**. The same save locations are available.

[Public streaming is free on Audius](https://help.audius.co/product/costs-and-fees). Artists control [download availability](https://help.audius.co/product/editing-your-release).

### Check the saved file

Suna reads the saved file on your phone. It can show codec, sample rate, channels and bitrate. For supported FLAC and PCM WAV originals, Suna also checks source bit depth. **FLAC · 24-bit · 96 kHz · Stereo** describes the recording. Audio output depends on your phone and listening device.

Android may need a moment to index a saved recording. Use **Library → Refresh** and check your filters. When you choose a different folder, open the file in Android’s Files app or share that folder with Suna in Settings. A heart or playlist entry saves an online reference. Choose the device copy for offline playback.

## Lyrics

Open **Lyrics** in the player. Choose an LRC or text file at any time. For an online song you can also tap **Look up lyrics**. Suna asks [LRCLIB](https://lrclib.net/docs) for that song and checks the artist, title and timing. Matches can be imperfect. Imported lyrics take precedence. Online results stay in memory for the session. The current timed line is highlighted and the view follows playback. Drag the lyrics to read ahead. Following resumes after a short pause or when you tap a timed line to seek.

## Player gestures

Swipe the artwork or mini-player left for the next song and right for the previous song. Swipe up on the mini-player to open Now Playing, or down on the artwork to minimize. Tap or drag the playback bar to seek. While dragging, slide up for finer control. Each horizontal move then covers a tenth of the normal distance. Keyboard arrows and accessibility actions step one second at a time.

Waveform peaks fill as Suna decodes supported audio while the player is visible. A flat section can mean silence, a position Suna hasn’t sampled yet, an unsupported audio path or Battery Saver. The bar still seeks when duration is available. Artwork colors, motion and player gestures have their own switches in Settings.

## What leaves the phone

Android grants the app-wide `INTERNET` permission at installation. Suna checks its own switch before opening online connections. The service you contact can see your IP address, the request and the app’s identifying HTTP headers.

| You choose | Destination and request |
| --- | --- |
| Submit a search, view a chart, open a link, radio mix, artist or collection | The selected service receives the search, filter, public link path or provider ID. Its image hosts may receive requests for visible artwork. |
| Open Discover, scroll for more, choose a mood or change languages | YouTube Music receives preset searches for the chosen languages and mood, or a cursor for more results. |
| Open an online daily mix | YouTube Music receives preset language queries, or Audius receives a chart request. Your likes and listening history stay on your device. |
| Queue a batch of downloads | Each recording is checked with its own service before saving. No playlist names or local tracks are sent. |
| Use Infinite autoplay on a stream | The current service receives its playing song ID for related results. The next stream uses that same service. Device music never triggers a related-song request. |
| Play, seek, advance a queue or control a stream from a widget | The song’s service and media hosts receive the ID and audio requests. YouTube playback uses an anonymous session in memory. A missing title can be requested when playback starts. |
| Find other versions | The original service receives its own song title without version labels or personal edits. |
| Refresh saved titles | Each service receives only its own requested recording IDs. |
| Download audio | YouTube and its media hosts receive the recording ID and audio requests. Fast Download requests two parts at once. AAC requests a playlist and its audio segments. A retry uses the same ID. The destination stays on your phone. |
| Try Audius after a playback error | Audius receives the online recording’s title and artist when available. Local edits stay on your device. |
| Download original | Audius and its media hosts receive the request. The destination and local folder name stay on the phone. |
| Look up lyrics | LRCLIB receives the streaming title and primary artist. Local filenames, tags and edits are excluded. |
| Share a song or open it in YouTube Music | Android passes the public song link to another app. |
| Tap **Latest release on GitHub** in **About Suna** | Android opens the public release page in an external app. This works independently of the streaming switch. Suna does not check for updates automatically. |

Read [Google’s privacy policy](https://policies.google.com/privacy), [YouTube’s terms](https://www.youtube.com/t/terms), the [Audius privacy policy](https://audius.co/documents/PrivacyPolicy.pdf) and [API terms](https://audius.co/documents/ApiTerms.pdf). Suna has no account system or analytics SDK. Device searches, audio and video files, local tags, listening history and playlist names stay local.

## Turn it off

Use **Settings → Privacy & backup → Online music**. Suna stops online playback and pending downloads, removes streams from the active queue and clears online session data, cached online artwork and stored online labels. Your saved playlist entries and favorites remain. Re-enable online music to use them again. Previously downloaded files stay on your device.

While online music is enabled, saved YouTube references can show a locally stored title, artist, album and duration for up to 28 days. Suna can keep eligible YouTube thumbnails in private cache storage for up to seven days, subject to the server’s expiry, 16 MiB and 256 files. A cached cover can appear after reopening Suna without a new request. Audius labels and covers stay in memory. Restorable Music saves keep recording IDs, formats, Fast Download choices and YouTube song labels locally. The labels expire after 28 days. The journal omits download addresses, local paths and document grants. Use **Refresh saved titles** if you see track IDs after a restart. Opening a paused queue alone sends no lookup.

History and saved positions have their own settings. If you enable **Remember songs by day**, day replay can include online song IDs. Playback of those entries still needs online music. Local backup and M3U8 export exclude online recordings. Keep a copy of important artist-enabled files separately.
