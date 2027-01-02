# Implementation ledger

| Priority | Deliverable | State |
| --- | --- | --- |
| P0 | Inspect workspace, SDK, naming and library choices | Initial review complete |
| P0 | Native Android project, Gradle wrapper and toolchain | Build verified |
| P0 | MediaStore, folder grants, indexing and durable library | Verified grant changes on Android 15 and replacement card IDs after a screen-off reconnect on 8.1 |
| P0 | Single playback service, queue, audio-only video and resume | Implemented and core path tested |
| P0 | Onboarding, home, library, search, playlists, video, player, settings | Implemented, UI navigation tested |
| P0 | Shuffle order and migration from the first database | Verified next, move, remove, restore and original order in Android 15 tests |
| P1 | Original brand, design system and adaptable layouts | Reviewed phone, tablet, large-text and high-contrast cases |
| P1 | Mixed playlist picker, filtering and saved order | Tested on Android 15 and in Room with an offline member |
| P1 | Sound shaping, sleep, loops, bookmarks, lyrics and output | Implemented, transition tests passed, hardware checks pending |
| P1 | Recommendations, local backup, shortcuts and widgets | Implemented, backup rollback and launcher tests passed |
| P0 | [Optional online music](ONLINE.md) | YouTube Music first, Audius second. Includes charts, artists, public collections, song radio, mixed queues, timed lyrics, direct YouTube Music downloads and artist-enabled Audius originals. |
| P0 | Discover by language, recommendations and infinite autoplay | [20 languages](ONLINE.md#discover-songs-by-language), an offline Home shelf and one cancellable suggestion from the playing source. [Five Android runs](TEST_REPORT.md#mixes-playback-and-downloads-on-android) and [live catalog checks](TEST_REPORT.md#live-music-and-file-checks) |
| P0 | Reuse online search results across tabs | [Request counts](TEST_REPORT.md#online-search-and-device-downloads) confirm two searches on three visits. A manual refresh checks the provider again. |
| P0 | Save a song to the device | [Music/Suna and the system picker](ONLINE.md#save-a-file-for-offline-listening) preserve the supplied audio. Opus uses a new container for the same encoded packets. [Android captures](GALLERY.md#search-and-save-to-your-phone) show the verified quality and offline playback controls. |
| P0 | Recover after a file is declined on Save | [Opus and M4A recovery](TEST_REPORT.md#download-recovery-on-android) passed on five Android versions. A [live AAC save](TEST_REPORT.md#live-file-requests-and-aac) succeeded for a recording that declined both direct formats. |
| P0 | Reduce the wait for YouTube Music downloads | [Timed transfers](TEST_REPORT.md#live-music-and-file-checks), saved Fast Download choice, speed, remaining time, equal M4A bytes, Opus packet checks, cancellation and single-request fallback. Physical phone timing remains open. |
| P1 | Kotlin coverage and build inputs | [Engineering review](ENGINEERING_REVIEW.md) with measured coverage, wrapper checks and device update tests |
| P1 | Local radio, playlist recommendations, versions, import review and listening calendar | [Feature guide](FEATURES.md#rediscover-your-library) and [Android checks](TEST_REPORT.md#discovery-and-day-replay) |
| P1 | Six home screen widgets and Settings gallery | [Android 12 launcher and background checks](TEST_REPORT.md#home-screen-widgets-on-android-12). Physical launchers still need verification |
| P0 | Visual, engineering and usability reviews | Completed the three passes on Android 15, including adaptive and large-text review |
| P1 | Battery Saver, focus interruptions and audio routing | Tested on Android 15, physical routes still open |
| P1 | Daily mixes, mood filters and Infinite Discover | [Ranking and data flow](ONLINE.md#made-for-you) · [Android evidence](TEST_REPORT.md#mixes-playback-and-downloads-on-android) |
| P1 | Background saves, Wi-Fi only and recovery | [Manager](ONLINE.md#manage-downloads) · [Process restart checks](TEST_REPORT.md#mixes-playback-and-downloads-on-android) |
| P1 | Player colors, gestures, waveform and lyrics | [Gallery](GALLERY.md#daily-mixes-and-player-controls) · [Seeking](ONLINE.md#player-gestures) |
| P1 | Format and device compatibility | [Five 1.4.0 playback runs](TEST_REPORT.md#mixes-playback-and-downloads-on-android), [five signed upgrades](TEST_REPORT.md#signed-updates-from-130) and [six decoder recovery runs](TEST_REPORT.md#decoder-recovery-regression-runs). Android 11 Bluetooth and physical device checks remain open |
| P1 | Explain missing access in empty library categories | [Verified Android 13 permission changes](TEST_REPORT.md#guidance-for-limited-libraries) and [Android 14 selected videos](TEST_REPORT.md#selected-videos-and-private-listening-on-android-14) |
| P1 | Fullscreen rotation and controls lock | [Checked phone and tablet behavior on Android 16](TEST_REPORT.md#fullscreen-orientation-on-android-16) |
| P0 | Build verification, screenshots and handoff | [Suna 1.4.0](https://github.com/shresthashim/suna/releases/tag/v1.4.0) published. [Download APK](https://github.com/shresthashim/suna/releases/latest/download/suna.apk) · [Verification](TEST_REPORT.md#suna-140-on-github) · [Screenshots](GALLERY.md) |
| P1 | Android download page | [Website](https://shresthashim.github.io/suna/) published. [1.4.0 browser and APK checks](TEST_REPORT.md#mobile-downloads-for-suna-140) · [Maintenance](WEBSITE.md) |
| P1 | Kotlin core and repository checks | [Module map](ARCHITECTURE.md#where-to-make-a-change) · [Android and JVM evidence](TEST_REPORT.md#kotlin-core-and-android-regression-checks) · [Contributor guide](../CONTRIBUTING.md) |
| P1 | Playback state and profile collection | [State ownership](ARCHITECTURE.md#state-ownership) · [Privacy regression](TEST_REPORT.md#read-only-playback-and-library-state) · [Startup and listening profiles](PERFORMANCE.md#collect-profiles-on-github) |
| Release | Signing, trademark and physical device matrix | [GitHub key rotation](RELEASE.md#github-apk) verified. [Original phone report](TEST_REPORT.md#preview-1-user-feedback). [Store and physical checks](RELEASE.md#production-gates) remain open. |
