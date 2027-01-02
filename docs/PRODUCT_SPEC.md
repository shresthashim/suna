# Suna Player

Suna (सुन) is a music and video library for people who own their files. The wordmark is **suna.** The line is **Just listen.** Suna must work in airplane mode from first launch. No Suna accounts, ads, purchases or tracking. The same APK can search and play online music after the listener opts in. Local playback, scanning, search, recommendations and file access never require a network.

## Primary journey

1. Choose Android media access or a specific folder. With existing access to audio, video or selected videos, open Library directly or go to Home. Skipping leaves all settings available.
2. Find audio, music videos and videos in one library. Filter by collection or folder, and search by metadata or filename.
3. Play a track or create a mixed playlist. Keep the mini-player accessible on browsing screens during confirmations, including after a queue change or title refresh.
4. Switch between watching and listening in place. Leave the app or lock the device and control playback through Android.
5. Return to the same queue, artwork, position and listening mode. User files stay untouched.

## Optional paths

- Skip media access, choose **Search → Online**, review the services and explicitly enable online music. Keep Online in main navigation once enabled. Open YouTube Music first. Offer Audius in the next tab. Switching providers alone sends no search. Reuse the same category, provider and query for five minutes and let the listener refresh. A public result uses the same queue, notification and background controls as a device track.
- Offer **Download audio** on the selected YouTube Music result. Offer Opus, M4A and AAC when available. Start direct files with a single request. Remember the listener’s **Fast Download** preference, retry in one pass when possible and show measured speed and estimated time left when the file size is known. If one file fails, explain why and ask before saving a different format of the same song. Keep artist-enabled Audius originals inside the Audius catalog. Offer Music/Suna on Android 10 and later. Show progress and cancellation, keep existing files intact and report the audio properties of the saved file. Direct saves should play offline without access to the whole library. When the listener selects a two-part transfer, show one progress indicator and check both parts before saving a single recording. Cancellation must stop both requests.
- Run saves in a dedicated foreground service. Keep at most 50 songs pending. Let the listener queue a loaded mix, album or playlist, choose Wi-Fi only and continue browsing or turn off the screen. Let them pause, cancel or restart individual saves in Music. A process restart must leave interrupted Music saves paused. Never reuse a file-picker grant.
- Keep stream references in mixed playlists. Turning off online music stops playback of streams and preserves the listener’s saved entries. A saved file from either catalog plays offline once Suna can read the local copy.
- Give **Discover** one to three remembered languages. Default to Nepali and English. Offer mood filters and load more as the listener approaches the end. Preserve visible songs and the scroll position while loading another page. Keep a manual action to load more.
- Build daily mixes independently for the device and each provider. Use only public searches or charts for new online candidates. Rank on the phone and respect the history switch. Keep the local mix available without a network.
- Let the listener swipe between songs, expand the mini-player, minimize Now Playing and seek precisely on the waveform. Keep button and accessibility alternatives. Follow timed lyrics unless the listener scrolls away.
- Keep **Infinite autoplay** off by default. Prepare one song after the final queue entry from the same source. Honor a manual choice, pause, repeat, A–B loop, sleep timer and removal of the suggested item.
- Show **Recommended songs** on Home. Suggest local recordings by artist, album, genre and playlist. Never send local labels to the provider for recommendations or version matching.
- Keep day replay off by default. Show pre-existing daily totals without inventing songs. Only store per-recording daily time with history and replay enabled. Provide a way to stop recording and clear that data.
- Offer all six [home screen widgets](FEATURES.md#home-screen-widgets). Placing or resizing a widget leaves the current playback state unchanged.

## Product priorities

Continuity, safe volume and correct permissions come first. Artwork, browsing speed and one-handed controls come next. Processing features must be opt-in, bounded and honest about format and route limits. Use the device's indexed metadata, local history and explicit choices for discovery. Label online recommendations with their source. Never send a local search, file, playlist, tag or listening history to a provider.

## Acceptance

Test empty, denied and partially granted libraries. Verify external changes, unavailable and corrupted files, queue mutation, play history, process recreation, interruptions, screen-off listening, video surface changes and large collections. Check narrow phones and wide layouts, font scaling, accessible transport labels and themes. The [feature report](FEATURES.md) links each area to the implementation and device checks. The [task ledger](TASKS.md) tracks remaining work.
