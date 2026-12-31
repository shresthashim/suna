# Online music

Suna starts offline. To stream without giving Suna access to your phone’s media, choose **Skip for now** on the welcome screen. Open **Search → Online → Enable online music**. If you grant media access later, the same player can queue both local and online recordings.

[Public streaming is free on Audius](https://help.audius.co/product/costs-and-fees). Artists can choose to sell releases or restrict downloads. Suna plays public songs and skips gated results. Your provider may charge for mobile data.

## Find a recording

- Enter a title or artist in **Songs** and submit. A song opens in Suna’s regular player. Tap the heart for **Online favorites**. Open the song menu for **Song radio**, queue actions, playlists and available downloads.
- Paste a public `https://audius.co/` song, album or playlist link in the online search field. Tracking parameters are discarded. Private, paid, restricted and unavailable releases may be missing.
- Open a weekly chart by genre or preview **Song radio**. Choose **Play all**, **Save playlist**, **Add to queue** or **Shuffle**. Nothing starts until you choose playback.
- Search **Playlists**. Check the playable count and order, then save a named list in Suna. A saved list is independent of the original curator’s future edits. One preview accepts up to 120 unique, public songs. An oversized provider response may fail before the preview opens.
- When a song has a public page, choose **⋯ → Share song link** to open Android’s share sheet. Only the public Audius URL goes to the app you choose.
- On a playing stream with a loaded title, choose **⋯ → Other versions**. This sends the original Audius title to Audius and filters for the same artist. A local song only searches your local files.
- Missing a song? **Search YouTube Music** opens the official service in another app or your browser. Its account, ads, availability, background playback and subscription rules apply there. Suna cannot play or download YouTube audio internally.

## Save a file for offline listening

Search under **Downloads** and choose a song’s **⋯ → Download original**. Suna checks for a public full-track download, displays the file type and size when known and opens Android’s local file picker. Choose **Music** or a folder you’ve shared. Suna rechecks access before transferring the original. The limit is 256 MiB per file. Keep Suna open while saving. You can cancel from the progress dialog.

The artist controls [download availability](https://help.audius.co/product/editing-your-release). Some artists allow streaming only, or require a purchase, sign-in or follow on Audius. Downloading a file does not grant redistribution rights.

Android may need a moment to index a saved recording. Use **Library → Refresh** or grant access to its folder in Settings. Choose the device copy for offline playback. A heart or playlist entry saves a reference and still needs the service.

## Lyrics

In the player, open **Lyrics**. Choose an LRC or text file at any time. For an online song you can also tap **Look up lyrics**. Suna asks [LRCLIB](https://lrclib.net/docs) for that song and checks the artist, title and timing against the recording. A close match is not guaranteed. Imported lyrics take precedence. Online results are held in memory for the session. Tap a timed line to seek.

## What leaves the phone

Android grants the app-wide `INTERNET` permission at install time. Suna checks its own switch before opening online connections. The switch defaults to off. The service you contact can see your IP address, the request and the app’s identifying HTTP headers.

| You choose | Destination and request |
| --- | --- |
| Search Audius, browse a chart, open a link, view a radio mix or playlist | Audius receives the submitted online query, chart filter, public link path or selected provider ID. Displaying online results can fetch artwork. |
| Play, seek, advance a queue or use a playback control or widget on a stream | Audius and its media hosts receive the requested track ID and audio requests. A restored track can request a title when it starts playing. |
| Find other versions of an online song | Audius receives its own title without version labels or personal edits. |
| Refresh saved titles | Audius receives the requested Audius track IDs. Suna keeps local favorites and playlist memberships separate. |
| Download original | Audius and its media hosts receive the track request. The destination and local folder name stay on the phone. |
| Look up lyrics | LRCLIB receives the streaming title and primary artist. Local filenames, tags and edits are excluded. |
| Share song link | Android receives a public Audius page link. You choose where to share it. |
| Search YouTube Music | Android passes the online search term to a separate app or browser only after a tap. |

Read the [Audius privacy policy](https://audius.co/documents/PrivacyPolicy.pdf) and [API terms](https://audius.co/documents/ApiTerms.pdf). Suna has no account system or analytics SDK. Device searches, audio and video files, local tags, playback history and playlist names stay local. The local library, imported lyrics and local playback work in airplane mode.

## Turn it off

Use **Settings → Privacy & backup → Online music**. Suna stops online playback, removes streams from the active queue and clears online session data. Your saved playlist entries and favorites remain. Re-enable online music to use them again. After a restart you can use **Refresh saved titles** to replace track IDs with names for the current session. Previously downloaded files stay on your device.

History and saved positions have their own settings. If you enable **Remember songs by day**, day replay can include online song IDs. Playback of those entries still needs online music. Local backup and M3U8 export exclude online recordings. Keep a copy of important artist-enabled files separately.
