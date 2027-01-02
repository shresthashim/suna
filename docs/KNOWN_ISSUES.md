# Known issues

## Library and playback

- Library backups and M3U8 exports omit online tracks. Keep the app installed during an update to preserve its references. Day replay details are also excluded from backups.
- Finding **Other versions** requires artist and title tags. Closely timed editions can have different intros. Check the playhead when switching between recordings.
- Day replay starts with new plays after enabling it. Earlier totals have no per-song breakdown. Missing media and disabled streams cannot play until access returns.
- Widget size, placement and pinning depend on the launcher. The Lyrics widget pauses automatic line changes in Battery Saver. Quick mix shares its source across pins.
- [Discover](ONLINE.md#discover-songs-by-language) uses language searches. An artist can sing in another language and songs can appear in more than one search. Language filters do not analyze the audio.
- [Infinite autoplay](ONLINE.md#infinite-autoplay) needs another accessible recording or a related result from the same service. A lookup that cannot finish while the last song is playing can leave the queue at its end.
- [Online music](ONLINE.md) needs a connection. If a recording is unavailable, try **Other versions** or **Try Audius**. Check the artist and timing when choosing another recording. Audius titles and expired YouTube labels may need **Refresh saved titles** after a restart.
- [Downloads](ONLINE.md#save-a-file-for-offline-listening) offer the formats available for that recording. Audius artists choose which originals to make available. A different folder may need to be shared with Suna before a song appears in the library. Check Android’s Files app if indexing takes a moment. Some formats expose only part of their audio details on older devices.
- The [download manager](ONLINE.md#manage-downloads) restarts an interrupted song from the beginning. Android can limit long background transfers. Pending Music saves may return paused. Reopen Downloads on Wi-Fi to continue a waiting save. A document chosen with **Choose location** needs to be selected again. Clearing recent activity leaves saved files intact.
- [Discover](ONLINE.md#discover-songs-by-language) can stop when a service returns repeated results, an empty page or no next page. Mood and language describe a search. [Daily mixes](ONLINE.md#made-for-you) can be short when the music library or available catalog is small.
- The [seek bar](ONLINE.md#player-gestures) shows peaks from the audio that has actually played while visible. Silent or unsampled passages, unsupported output and Battery Saver can leave a flat section. Timed lyrics need timestamps.
- If YouTube Music lists a format and then [declines the file after Save](ONLINE.md#if-a-file-is-declined-after-save), try **AAC** when available. Confirm the new format before saving. The service may also decline every format for a recording.
- YouTube Music [download times](TEST_REPORT.md#live-music-and-file-checks) vary by recording, server and connection. **Fast Download** is optional and remembers your selection. If a two-part download restarts in one pass, progress may reset once and use more data.
- An Android 12 emulator logged [window focus timeouts during a locked-screen test](TEST_REPORT.md#optional-online-music-on-android-12). The audio-control retests passed on the updated APK and a [fresh Android 14 installation](TEST_REPORT.md#android-14-verification). Confirm headset and lock-screen controls on a phone.

## Hardware and production

- Suna is already used in music software. The name, tagline and artwork still need market-specific clearance. See [release checks](RELEASE.md).
- Bluetooth routing, calls, removable storage, battery drain and device codecs need physical hardware validation. [Virtual SD card checks](TEST_REPORT.md#removable-storage) cover Android's eject and remount events. A sudden physical disconnect may leave no time to close the file. If a card returns with new media IDs, [automatic reconnection](TEST_REPORT.md#reconnecting-a-card-on-android-81) needs an unambiguous match with complete file metadata.
- Android, container and device decoders determine playable formats. On Android 8.0 FLAC may be unavailable. Suna uses integer output on Android 8 and 9 to prevent an MP3 decoder crash. See the [compatibility results](TEST_REPORT.md#android-8-playback-and-legacy-storage). The [single retry for a failed video decoder](TEST_REPORT.md#recovering-a-video-decoder-on-android-17) needs another decoder on the device. DRM and proprietary codec support cannot be guaranteed.
- The Android 17 [16 KB test](TEST_REPORT.md#android-17-first-launch-in-airplane-mode) simulated the app page size on an emulator. The [GitHub verifier](RELEASE.md#verify-a-github-download) checks file alignment. Confirm playback on an ARM phone with a 16 KB kernel before a store release.
- An Android 11 emulator logged [Bluetooth service exceptions](TEST_REPORT.md#decoder-recovery-regression-runs) while rapidly changing tracks. Suna keeps the full queue inside Suna on Android 11. Retest rapid track changes with Bluetooth enabled and check play, pause and skip on a physical headset.
