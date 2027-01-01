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

- **YouTube needs sign-in** means playback stops. Tap **Open YouTube Music** to use a compatible app or browser, where YouTube’s account, ads and subscription rules apply. Returning to Suna does not transfer a login.
- **Try Audius** searches Audius for the online title and artist when known. Check the recording before playing it. The queue stays in place while you browse. There is no automatic search on another service.
- A queue may skip an unavailable recording. A connection error pauses playback so you can retry after reconnecting. Your device library works without either service.

## Save a file for offline listening

Already listening online? Open **⋯ → Find a download on Audius** to search for a downloadable version. Compare the artist and recording before you save. Opening the menu alone sends no search. [See the download screens](GALLERY.md#search-and-save-to-your-phone).

1. Open **Search → Online → Audius → Downloads**. Enter a title or artist. Look for the download arrow beside a track. You can also use **⋯ → Download original**.
2. Check the format and size. On Android 10 and later, **Save to Music** puts the file in `Music/Suna` on your phone. On any supported version, **Choose location** opens Android’s file picker.
3. Keep Suna open during the transfer. You can cancel from the progress dialog. Each file can be up to 256 MiB.
4. Review the saved filename, size and audio details. Use **Play now** when the file appears in your library. Find it later under **Library → Downloads**, even with online music off.

Suna keeps the artist’s file as supplied. The quality shown after saving comes from the local recording. You may see the codec, sample rate, channels and bitrate. For supported FLAC and PCM WAV recordings, Suna also checks the source bit depth. For example, **FLAC · 24-bit · 96 kHz · Stereo** describes what is in the file. The actual output depends on your phone and audio device.

[Public streaming is free on Audius](https://help.audius.co/product/costs-and-fees). Artists control [download availability](https://help.audius.co/product/editing-your-release). Some releases require a purchase, sign-in or follow on Audius. Downloading a file does not grant redistribution rights.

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
| Try Audius or Find a download on Audius | Audius receives the online title and artist when available. Download searches omit common version labels. Personal edits stay on the device. |
| Download original | Audius and its media hosts receive the request. The destination and local folder name stay on the phone. |
| Look up lyrics | LRCLIB receives the streaming title and primary artist. Local filenames, tags and edits are excluded. |
| Share a song or open it in YouTube Music | Android passes the public song link to another app. |
| Tap **Latest release on GitHub** in **About Suna** | Android opens the public release page in an external app. This works independently of the streaming switch. Suna does not check for updates automatically. |

Read [Google’s privacy policy](https://policies.google.com/privacy), [YouTube’s terms](https://www.youtube.com/t/terms), the [Audius privacy policy](https://audius.co/documents/PrivacyPolicy.pdf) and [API terms](https://audius.co/documents/ApiTerms.pdf). Suna has no account system or analytics SDK. Device searches, audio and video files, local tags, listening history and playlist names stay local.

## Turn it off

Use **Settings → Privacy & backup → Online music**. Suna stops online playback, removes streams from the active queue and clears online session data and stored online labels. Your saved playlist entries and favorites remain. Re-enable online music to use them again. Previously downloaded files stay on your device.

While online music is enabled, saved YouTube references can show a locally stored title, artist, album and duration for up to 28 days. Audius titles stay in memory. Use **Refresh saved titles** if you see track IDs after a restart. Opening a paused queue alone sends no lookup.

History and saved positions have their own settings. If you enable **Remember songs by day**, day replay can include online song IDs. Playback of those entries still needs online music. Local backup and M3U8 export exclude online recordings. Keep a copy of important artist-enabled files separately.
