# Online music

Suna starts offline. [See the welcome screen](screenshots/online-welcome.png). Tap **Skip for now** on the welcome screen if you only want to stream. Go to **Search → Online → Enable online music**. **YouTube Music** opens first. Switch to **Audius** to explore its catalog or find artist-enabled downloads. Both services use the same player, favorites, playlists, sleep timer, queue and home screen widgets. Your mobile carrier may charge for data.

## Find a recording

1. Select a service, choose a category and submit a title or artist. Typing alone sends no search. **Load more** fetches another page when available.
2. Tap a song to play it, or open **⋯** to play it next, add it to your queue, save it to a playlist or explore **Song radio**. The heart keeps a link under **Online favorites**. A shared link includes a public song address.
3. Open an artist or playlist. YouTube Music also has albums, singles, video audio and global charts. Audius offers weekly charts by genre. Check the loaded tracks, then play, shuffle, queue or save a named copy. A copy contains up to 120 unique songs and stays independent of later edits by the curator. Large lists may be partial.
4. To change a recording, open **⋯ → Other versions** on the playing song. Suna searches its original service for similar titles by the same artist. Check the playhead when changing versions. The search for a local song stays on your phone.

You can paste a public YouTube, YouTube Music or Audius song or playlist URL into Online search. Suna recognizes short YouTube links, supported channel links and Audius album links. An accepted link selects its own service. Only the public identifier or path is used. Tracking parameters are discarded.

Switch from **Songs** to **Albums** and back to return to the same list and scroll position. Suna reuses results for five minutes when the service, category and search text match. **Refresh** checks again immediately. The clear button removes recent results, as does turning online music off. Searches stay in memory and disappear when the app process ends.

## When playback is unavailable

Suna plays public streams. If a song appears in search but won’t play, here are your options.

- Tap **Open YouTube Music** to open the recording in a compatible app or browser.
- **Try Audius** searches Audius for the online title and artist when known. Check the recording before playing it. The queue stays in place while you browse. There is no automatic search on another service.
- A queue may skip an unavailable recording. A connection error pauses playback so you can retry after reconnecting. Your device library works without either service.

## Save a file for offline listening

### YouTube Music

1. Open **Search → Online** and search for a song. Tap the download arrow next to the recording or choose **⋯ → Download audio**. The menu keeps the song title in view while you scroll. Drag the handle down to close it.
2. Check the title and artist. Choose **Opus**, **M4A** or **AAC** from the formats shown. Suna displays the bitrate and size when supplied. Switching formats updates the estimate without starting a download.
3. On Android 10 and later, tap **Save to Music** for `Music/Suna`. Use **Choose location** on any supported version to open the Android file picker.
4. Keep Suna open during the transfer. Cancel from the progress dialog if needed. The limit is 256 MiB per file. For long recordings, Suna offers the highest bitrate in each format that fits.
5. Review the saved file and tap **Play now** when it appears in your library. Files in `Music/Suna` appear under **Library → Downloads** and play even with online music off. [See the screens](GALLERY.md#search-and-save-to-your-phone).

Suna keeps the supplied audio quality. It prefers Opus at 96 kbps or higher when available and saves the unchanged packets in an `.opus` file. Choose **M4A** for compatibility with more players. A direct M4A keeps its original bytes. **AAC** uses a separate audio playlist for the same recording. Suna checks the playlist, joins complete audio frames into an `.aac` file and checks the duration. The final size appears after saving.

### If a file is declined after Save

The service can list a format, then decline the file request (403). If **Try another format** appears, check the new selection. Try **AAC** when offered, then tap **Save to Music** again or choose a new location. You can also pick AAC from the start. Some recordings have no alternative.

Suna waits for your confirmation and keeps the same song. A sign-in requirement or a rate limit ends the attempt. Changing folders won’t resolve a declined request. [See the recovery screen](GALLERY.md#search-and-save-to-your-phone).

### Download speed

Opus and M4A start with a single request. For files with a known size of at least 256 KiB, **Parallel download** can fetch two parts at once. This switch applies only to the current save. Leave it off if you’ve seen failures. Suna releases private temporary storage when the transfer finishes or you cancel. If space is tight, it uses one request.

The progress indicator can restart once if a server cannot deliver matching parts or reports a temporary error. A restart can use extra data. Suna checks the same recording and format again before it saves anything. Opening the song menu never submits a search. [Compare single and parallel transfers](TEST_REPORT.md#live-file-requests-and-aac).

### Audius

Choose **Search → Online → Audius → Downloads** and enter a title or artist. An arrow appears beside eligible recordings in Audius. Tap it or use **⋯ → Download original**. The same save locations are available.

[Public streaming is free on Audius](https://help.audius.co/product/costs-and-fees). Artists control [download availability](https://help.audius.co/product/editing-your-release).

### Check the saved file

Suna reads the saved file on your phone. It can show codec, sample rate, channels and bitrate. For supported FLAC and PCM WAV originals, Suna also checks source bit depth. **FLAC · 24-bit · 96 kHz · Stereo** describes the recording. Audio output depends on your phone and listening device.

Android may need a moment to index a saved recording. Use **Library → Refresh** and check your filters. When you choose a different folder, open the file in Android’s Files app or share that folder with Suna in Settings. A heart or playlist entry saves an online reference. Choose the device copy for offline playback.

## Lyrics

Open **Lyrics** in the player. Choose an LRC or text file at any time. For an online song you can also tap **Look up lyrics**. Suna asks [LRCLIB](https://lrclib.net/docs) for that song and checks the artist, title and timing. Matches can be imperfect. Imported lyrics take precedence. Online results stay in memory for the session. Tap a timed line to seek.

## What leaves the phone

Android grants the app-wide `INTERNET` permission at installation. Suna checks its own switch before opening online connections. The service you contact can see your IP address, the request and the app’s identifying HTTP headers.

| You choose | Destination and request |
| --- | --- |
| Submit a search, view a chart, open a link, radio mix, artist or collection | The selected service receives the search, filter, public link path or provider ID. Its image hosts may receive requests for visible artwork. |
| Play, seek, advance a queue or control a stream from a widget | The song’s service and media hosts receive the ID and audio requests. YouTube playback uses an anonymous session in memory. A missing title can be requested when playback starts. |
| Find other versions | The original service receives its own song title without version labels or personal edits. |
| Refresh saved titles | Each service receives only its own requested recording IDs. |
| Download audio | YouTube and its media hosts receive the recording ID and audio requests. Parallel download requests two parts at once. AAC requests a playlist and its audio segments. A retry uses the same ID. The destination stays on your phone. |
| Try Audius after a playback error | Audius receives the online recording’s title and artist when available. Local edits stay on your device. |
| Download original | Audius and its media hosts receive the request. The destination and local folder name stay on the phone. |
| Look up lyrics | LRCLIB receives the streaming title and primary artist. Local filenames, tags and edits are excluded. |
| Share a song or open it in YouTube Music | Android passes the public song link to another app. |
| Tap **Latest release on GitHub** in **About Suna** | Android opens the public release page in an external app. This works independently of the streaming switch. Suna does not check for updates automatically. |

Read [Google’s privacy policy](https://policies.google.com/privacy), [YouTube’s terms](https://www.youtube.com/t/terms), the [Audius privacy policy](https://audius.co/documents/PrivacyPolicy.pdf) and [API terms](https://audius.co/documents/ApiTerms.pdf). Suna has no account system or analytics SDK. Device searches, audio and video files, local tags, listening history and playlist names stay local.

## Turn it off

Use **Settings → Privacy & backup → Online music**. Suna stops online playback, removes streams from the active queue and clears online session data and stored online labels. Your saved playlist entries and favorites remain. Re-enable online music to use them again. Previously downloaded files stay on your device.

While online music is enabled, saved YouTube references can show a locally stored title, artist, album and duration for up to 28 days. Audius titles stay in memory. Use **Refresh saved titles** if you see track IDs after a restart. Opening a paused queue alone sends no lookup.

History and saved positions have their own settings. If you enable **Remember songs by day**, day replay can include online song IDs. Playback of those entries still needs online music. Local backup and M3U8 export exclude online recordings. Keep a copy of important artist-enabled files separately.
