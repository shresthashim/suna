# Progress

[Download the stable APK](https://github.com/shresthashim/suna/releases/latest/download/suna.apk) or read the [latest release notes](https://github.com/shresthashim/suna/releases/latest). Dated entries below preserve earlier results.

## 2026-12-28 · Discovery

- Confirmed an empty GitHub repository and empty workspace. Bootstrapped main and began topic branches.
- Inspected the Android SDK, JDK and available design tools. Began a separate Android 15 emulator setup. No physical device was connected.
- Reviewed Media3, storage permissions, accessibility and design options. Identified potential conflicts in naming. Public release remains on hold.
- Prepared to use a checksum-pinned Gradle distribution. No Android build or functional tests claimed at this checkpoint.

## 2026-12-28 · Design masters

- Rendered and compared the three identity studies, final wordmark, store art and icon sheet. Selected the contour mark. Revised the lowercase n, clipped cover previews and adjusted the feature graphic fade.
- Created scalable fallback artwork, splash, Android adaptive and monochrome marks. Compiled all resources with Android Build Tools 36 aapt2.
- Confirmed boot of an isolated Android 15 x86_64 AOSP emulator. A concurrent Gradle invocation hit a wrapper download lock. Sequenced the next build behind the distribution download.

## 2026-12-28 · Library foundation

- Regenerated the wrapper with Gradle 9.6.0. Compose UI required minor SDK 37.1, so installed that platform and confirmed AAR compatibility.
- Added the versioned Room schema, DataStore settings, per-volume generation reconciliation, persisted document-tree traversal, local matching and filtering.
- Corrected a second deletion in test cleanup. Passed nine JVM and four Android 15 emulator tests. The core debug APK compiles. It is an intermediate library build without a launcher activity yet.

## 2026-12-28 · Service and audio

- Added a MediaSessionService, controller binding, track mode management, timed pause, queue persistence, optional nine-band DSP and a fixture generator.
- An instrumented AAC decode exposed a shared zero-length Media3 buffer. Fixed the processor to return early on empty input. Two subsequent connected runs passed.
- Latest checkpoint has 13 passing JVM tests and 5 connected tests. The emulator used a real synthetic MP4. The UI binding is next.

## 2026-12-28 · Native interface and first review

- Implemented launch, permissions, home, browsing, search, album/artist/folder details, playlists, player, lyrics, queue, fullscreen, equalizer, timer, settings, statistics and document workflows.
- Verified the denial path, Settings re-grant, automatic discovery of nine audio files and two videos, seeking and persistent restore. Corrected a wrapped Nepali wordmark, EQ spacing and the surface lifetime race between preview and fullscreen.
- Observed landscape video and PiP, pause and resume while asleep and a restored video position after an emulator restart. Fixed a transient empty-queue redirect caught by a Compose navigation test.
- Removed the transitive Media3 network-state permission and confirmed the APK has no network or microphone permissions. Passed 16 JVM tests and 6 Android 15 tests. Lint, release profiling and further review follow.

## 2026-12-28 · Interface verification

- Fixed all debug lint errors and restricted service binding. Rechecked the MediaController and background tests against the private service.
- Tested folder-only discovery on a new install. Excluded M3U8 files advertised by a provider as audio, then confirmed the playlist disappeared and the Nepali title stayed on one line. Added regression coverage.
- Passed 18 JVM and 6 Android tests. Debug lint completed with five warnings. The adaptive launcher remains qualified for API 26 after moving the resource broke linking.

## 2026-12-28 · README and visual review

- Captured fifteen screens from the Android app with original synthetic recordings, including the same MP4 one second apart in Watch and Listen.
- Wrote the setup guide, reproduced the sample playlist import and validated all local documentation targets. Found single-item label errors during the screenshot review.

## 2026-12-28 · Launcher controls

- Added generic launcher shortcuts and a resizable, non-polling widget with compact and tall layouts. Corrected completed-track restoration.
- 18 JVM tests and eight Android tests passed. A rapid switch from preview to fullscreen reproduced a black picture after widget-initiated playback. The next review will verify decoded pixels through the transition.

## 2026-12-28 · Video regression review

- Replaced the embedded PlayerView with a Media3 Compose surface. Enable video only when a real output has dimensions. Added an Android display check to the navigation test.
- Tested background return, paused handoff, English subtitle selection and portrait and landscape caption placement. Two full connected test runs passed in succession after removing stale test surface ownership.

## 2026-12-28 · Sound and transitions

- Implemented optional song crossfade in one audio sink and allowed high-resolution float output when available. Added a capability check for Android spatial audio and a legacy headphone effect for API 26–31.
- Passed 21 JVM and 10 Android tests. Measured one second of overlap on both WAV and MP3 inputs. The emulator reports no spatial audio support. Started the first release build.

## 2026-12-28 · Packaging and performance tools

- Produced an early unsigned APK and App Bundle. Checked release lint, permissions, exported components and 16 KB alignment. The debug manifest had an unnecessary exported test activity. Replaced it with a private host.
- Added AndroidX Macrobenchmark, isolated the profiling application ID and generated startup and library journeys on Android 15. An interrupted run was discarded and its 48 owned fixture rows were removed. Captured profiles through repeated launch, playback, queue and search paths.
- Validated 22 JVM and 11 Android tests, including 10k and 50k library workloads. Added a release dependency inventory and the Protocol Buffers license to Settings.

## 2026-12-28 · Engineering review

- Replaced periodic paused-state polling with event-driven timing. Restricted metering to visible owners. Moved playlist mapping off the main thread, coalesced pending writes and avoided full queue enumeration for metadata notifications.
- Fixed recovery after a damaged item to honor a subsequent Pause. Added an explicit fallback for silent video and improved search work cancellation and cache reuse.
- Verified 29 JVM tests and three successive 15-test Android runs. The 2,000-entry playback stress test retained the current recording. Logged one Android framework window warning for follow-up.

## 2026-12-28 · Access and portability review

- Gated cached media, queue restoration and backup on current permissions. Preserved playlist identifiers when two access methods point at the same recording.
- Reproduced video revocation, selected-only access and process death during a folder grant. Verified overlap with both automatic and folder-based discovery.
- Bound file selection to the original destination, capped backup output and made restore transactional through the end of the document. Passed 34 JVM and 18 Android tests with no skips.

## 2026-12-28 · Usability review

- Corrected narrow layouts at 160% and 200% text size and added a wider Home and Library. Reviewed large-screen playback while resizing. Verified menu and drag reordering, including moving a playing item to the end of an eleven-item queue.
- Separated horizontal EQ scrolling from gain changes, added range and queue actions, adjusted contrast and corrected plurals. Expanded the README with tablet images and a [nine-second recording](screenshots/watch-listen.gif).
- Reproduced an audio rebuffer on switching to Watch and a brief black preview in both directions. Retained the encoded sync sample where possible and synchronized the picture with actual surface state. Confirmed three clean captures and checked the rendered frame, media clock and audio underruns.
- The emulator stopped during one connected run. Rebooted it, restored all three animation scales and ran the full suite again. All 36 JVM and 20 connected cases passed with no skips. Hardware and release checks remain.

## 2026-12-28 · Power and interruptions

- Verified automatic Battery Saver handling with a meter and active session. Reduced retained artwork under memory pressure.
- Tested temporary focus loss, manual pause and a simulated Android Telecom call. Corrected the transport action during pending resume.
- Changed headphone profile selection to follow the actual AudioTrack. Tested the route on Android 15 and checked mixed outputs with unit tests. A wired headset could not be attached to this emulator.
- All 40 JVM and 21 connected tests passed.

## 2026-12-28 · Format and metadata review

- Checked output for 16 audio and video samples on Android 15. Fixed a silent advancing clock on unsupported ALAC and MPEG sources. Verified the next playable item after each unsupported sample.
- Read source stream details independently of playback. Verified header inspection, embedded lyrics and ReplayGain tags. Extended the mini player to the tools and detail screens.
- Added the [sample results](TEST_REPORT.md#format-checks) and updated the gallery. All 40 JVM and 22 connected tests passed.

## 2026-12-28 · Folder refresh and privacy

- Reproduced a stale library with a persisted folder and both automatic grants denied. Verified automatic additions, removals and return from the background after changing notification and generation checks.
- Hid merged access paths together and tested independent drives and copies. Guarded against incomplete document-provider listings.
- Reset pending listening time across preference changes and history clearing. Confirmed disabled history and resume behavior against Room and DataStore. The JVM suite passed 41 cases.

## 2026-12-28 · Playlist editing

- Added a searchable picker and a reorder view for mixed playlists. Checked persistence after a force-stop and the independent playback queue. Covered missing entries in Room.
- Corrected large-type controls on compact phones. Verified picker state across the mini player and activity recreation. Added three captures to the [gallery](GALLERY.md#make-a-collection).
- 41 JVM and 24 Android 15 tests passed with zero skips. The host log collector reported a closed stream at teardown. The test XML recorded all 24 results.

## 2026-12-29 · Shuffle and queue restoration

- Reproduced a different next track during shuffle. The queue now shows Media3's playback order and persists each occurrence by rank in [Room schema 2](../app/schemas/com.suna.player.data.SunaDatabase/2.json). An older queue retains its entries and position.
- A migration test exposed a Kotlin serialization mismatch in the Android test runtime. Aligned the debug runtime with Room's test helper. The migration and playback tests then passed, including duplicate tracks. Verified nine saved ranks and the system Next command after a force-stop.
- The interrupted full test run left no results. Rebuilt the Android 15 lab, validated the bundletool checksum and rebuilt the debug and profile APKs. All 44 JVM tests passed. Debug lint reported three warnings and no errors.
- The repeat run passed all 26 connected tests on Android 15 with no failures or skips. Corrected the sample library copy command after the directory-dot form failed on the fresh emulator.

## 2026-12-29 · Android 8 playback

- Replaced the Android 10 test gates with real MediaStore fixtures for Android 8 and 9. Confirmed deletion of the generated provider rows. Device tests now use local content URIs for all sixteen codec samples on legacy storage.
- Fixed an Android 8.0 native MP3 decoder crash and the missing MP3 overlap on this system. Verified the title change against audio output timing. Added a regression test for the final buffer.
- Caught a false success from a failed Android test APK install, then verified the Gradle guard rejects empty reports. The clean run passed 45 JVM and 26 Android 8.0 tests. See the [compatibility notes](TEST_REPORT.md#android-8-playback-and-legacy-storage).

## 2026-12-29 · Audio precision

- Reproduced the native decoder crash on Android 9. After extending the integer output guard through API 28, all 26 cases passed.
- Caught effects bypass on a standard FLAC file with a new assertion on Android 15. Reserved floating-point decoding for higher-precision sources. Verified PCM16 processing on standard files and the separate high-resolution path on Android 10. All 26 cases passed there.

## 2026-12-29 · Library compatibility

- Used the Android 10 genre table to reproduce and correct empty genre collections before API 30. Verified Jazz in search and collection views.
- Corrected the first launch when Android has already granted all media access. Verified the welcome screen and eleven-item library in the running app. All 28 tests passed on the Android 10 emulator.

- Repeated the 28 device tests on Android 15 with zero skips. Verified 45 JVM tests, debug lint with no errors, the profile APKs and a new 198-frame Watch and Listen capture. Regenerate startup profiles to replace stale class and method references in the build log.

## 2026-12-29 · Silent video playback

- Reproduced silent video advancing with no visible preview on Android 8.1. Added a short handoff window and checked that a playable soundtrack still continues in the mini player.
- The two new cases passed on Android 15, followed by a 12-test playback and navigation run and 45 JVM tests. See [minimizing a video](TEST_REPORT.md#minimizing-a-video).

## 2026-12-29 · Removable storage

- Ejecting the active virtual SD card on Android 15 caused Android to terminate the process. With the new storage listener the process survived, including during screen-off playback. A preloaded card track could leave the queue without interrupting the current phone track.
- Corrected a stale library row under a persisted folder grant. Checked unavailable, partial and reconnected [playlist screens](GALLERY.md#a-drive-comes-back) and a paused video thumbnail. The playlist kept all three slots.
- 47 JVM tests passed and debug lint reported no errors. One Android 15 run ended when the emulator went offline. Confirmed the leftover zero-byte test URI, cleaned it up and repeated the suite. All 30 tests passed with zero skips. The original nine audio files and two videos remained.

## 2026-12-29 · Card reconnects with new media IDs

- Android 8.1 changed the MediaStore ID each time a portable volume returned. Reproduced lost links to a favorite and a playlist. The previous APK failed both new Room checks. The updated APK passed all six library tests.
- Added conservative same-drive matching, retained playlist order and handled late rows after the screen turns back on. Verified [foreground and screen-off recovery](TEST_REPORT.md#reconnecting-a-card-on-android-81) in the running app.
- All 52 JVM tests and all 34 Android 8.1 tests passed with zero skips. The emulator retained nine songs and two videos. Debug lint reported zero errors and three warnings.

## 2026-12-29 · Further identity screening

- Rechecked the competing music listing, app name and tagline. The US listing describes sound and music-selection software. A secondary source reports a renewal in 2025. The UK application found in the search is listed as withdrawn. See the [screening record and remaining checks](RELEASE.md#name-and-tagline).
- The official US and UK case records still need direct confirmation. Distribution remains on hold.

## 2026-12-29 · Android 8.0 through 13

- Ran all 34 tests on each API from 26 to 33. Verified 272 completed cases without failures or skips. See the [playback measurements](COMPATIBILITY.md). Added a report tool that checks matching test names, complete sample output and isolated timing data. Six Python tests passed.
- Checked Android 10 card events, Android 12L spatial audio availability and Android 13 media controls with audio access alone. The Videos tab needs clearer guidance when access is off.

## 2026-12-29 · Limited library access

- Added specific messages for missing audio, video and selected-video access. The playlist picker distinguishes a full playlist from inaccessible recordings. A music video can be classified from the video menu.
- Verified [Android 13 permission recovery](TEST_REPORT.md#guidance-for-limited-libraries) with both permissions changed separately. In landscape at 200% text size, the [playlist and lyrics actions](GALLERY.md#small-screens-and-larger-text) now fit without scrolling.
- Passed 56 JVM and 34 Android 13 tests with zero skips. Debug lint reported zero errors and three warnings. Replaced the Android 13 measurements with the clean run on the updated APK.

## 2026-12-29 · Android 14 selected videos

- Passed all 34 Android 14 tests and verified the [permission and playback journey](TEST_REPORT.md#selected-videos-and-private-listening-on-android-14). Sharing a second video kept a previously hidden recording out of the library until it was explicitly restored.
- Confirmed the same paused position in Listen and Watch after screen-off playback. With history off, play counts and daily listening stayed empty.

## 2026-12-29 · Android 16 fullscreen controls

- Reproduced a landscape reset after unlocking the controls and a rotate button with no effect on a 720 dp tablet. Verified [the corrected behavior](TEST_REPORT.md#fullscreen-orientation-on-android-16) in both layouts. Android retains control of rotation in multi-window mode.
- Passed 59 JVM and 34 Android 16 tests, zero skips. Debug lint reported zero errors and three warnings. The clean boot and connected run showed no crash or ANR events.

## 2026-12-29 · Android 17 with 16 KB userspace

- Verified [first launch with pre-granted access](TEST_REPORT.md#android-17-first-launch-in-airplane-mode) for songs or videos separately. The welcome screen offers Open library for either permission or selected videos.
- The first Android 17 run had five failures. Reproduced the H.264 failure manually. Added a one-time video decoder retry, kept a paused session paused and repeated the entire suite in airplane mode. [All 34 tests passed](TEST_REPORT.md#recovering-a-video-decoder-on-android-17).
- The 4 GB AVD ran the test APK directly after Gradle built it. Validated raw AndroidJUnitRunner results and matching logs. Nine Python tests and 62 JVM tests passed. Debug lint reported no errors and three warnings.

## 2026-12-29 · Standard Android 17 image

- API 37.2 reported 4 KB pages. [All 34 cases passed](TEST_REPORT.md#standard-android-17-image) in airplane mode with the same two APKs as the 16 KB run. Neither Android 17 run recorded an app crash or ANR.

## 2026-12-29 · App name overlap

- Verified two different Apple listing IDs and developers using Suna in music software. Added both links to the [screening record](RELEASE.md#name-and-tagline). The app name and tagline remain provisional. The US and UK case portals did not provide authoritative current status during this check.

## 2026-12-29 · Decoder recovery checkpoint

- Matched the debug APK and instrumentation APK across [six complete runs](TEST_REPORT.md#decoder-recovery-regression-runs) and documented the format comparison. Rechecked the stored debug APK after an interrupted Android 11 run.
- Further device tests and release profiling are paused. Use [disk-backed emulator storage and sequential setup](COMPATIBILITY.md#run-the-apks-directly) on a host with enough headroom. Keep Android 11 Bluetooth verification open.

## 2026-12-29 · GitHub Preview 1

- Built and verified the non-debuggable preview using the development signer. The debug and preview checks passed in resource-limited builds without an emulator. [Recorded the checks and limitations](TEST_REPORT.md#github-preview-1).
- Published the 0.1.0 APK and checksum as a pre-release and compared an anonymous download against the original. Added a [README install guide](../README.md#install-on-android), QR code and direct APK link.
- Kept production signing and store distribution on hold. Real-device installation, updates, audio routes and the Android 11 Bluetooth workaround still need testing.

## 2026-12-29 · Preview handoff

- Validated the public download, rendered README links and GitHub feedback form. Added [device checks](RELEASE.md#on-device-checks) for install, upgrade, offline playback and Bluetooth.
- Verified the [local unsigned APK and bundle](TEST_REPORT.md#local-production-artifacts). Preserved the R8 mappings privately. The preview, lint and release builds ran separately with a 3 GiB hard limit and zero swap allocation in each build scope.
- Compiled both benchmark targets and tested export of numeric measurements without trace paths. Keep the earlier Android 15 timing data labeled as historical.

## 2026-12-29 · First preview feedback

- Recorded [positive feedback from a realme 9 Pro+ on Android 14](TEST_REPORT.md#preview-1-user-feedback). The published APK and automated test counts are unchanged.

## 2026-12-29 · Six home screen widgets

- Kept the existing player component for Minimal. Added Artwork, Vinyl, Lyrics, Quick mix and AMOLED, all tied to the same playback service. Added an in-app preview gallery and selection of Daily mix, Favorites or a saved playlist.
- Bound six simultaneous widgets to a test host on Android 12 and exercised the system pin dialog in Quickstep. Fixed background lyric timing after comparing the widget with three known LRC timestamps. See [device checks and interruptions](TEST_REPORT.md#home-screen-widgets-on-android-12).
- Added checks for the six provider declarations to the package verifier and prepared version code 3 for an in-place update from the previous GitHub preview.

## 2026-12-31 · Optional online music

- Kept device search and playback offline by default. The main package now includes Internet permission for explicitly enabled online actions. Added [online music and privacy](ONLINE.md).
- Added public Audius song and playlist searches, shared links, weekly genre charts, related songs, streaming controls, mixed playlists and artist-approved download selection. YouTube Music opens externally.
- Kept provider metadata in memory. Saved lists, queue and favorites resolve from provider IDs. Only an explicit lyric lookup on a stream can send its provider title and artist to LRCLIB. Local lyric files take priority.
- Recorded [Android 12 tests](TEST_REPORT.md#optional-online-music-on-android-12) including screen-off controls, process restart and actual offline playback of an artist-enabled original. The earlier realme check applies to 0.1.0 only.

## 2026-12-31 · Playlists, listening history and versions

- Added on-device Song radio, playlist suggestions, Forgotten favorites and a Quick mix source. Local selection uses accessible recordings only.
- Migrated Room to schema 3 and kept aggregate totals separate from optional song details. Added a week view, calendar, yearly bars, all-time stats and replay for the current 90-day window.
- Added import review, version switching in the current queue slot, public song link sharing and a player layout that measures controls before artwork.
- Checked [45 Android 12 tests](measurements/connected/api31-0.2.json), 91 JVM cases, 20 Python tests and a separate set of [screen and playback checks](TEST_REPORT.md#discovery-and-day-replay). Updated the [gallery](GALLERY.md) and GitHub description. The local roadmap stays out of source control.

## 2026-12-31 · GitHub preview update

- Built version code 3 from [`6f4fcd9`](https://github.com/shresthashim/suna/commit/6f4fcd9e313a11c962438664c2e1231e50440171). Verified the in-place update from the first GitHub preview and recorded [package and device evidence](TEST_REPORT.md#installable-preview).
- Published 0.2.0 Preview 1 with an APK and checksum. Downloaded the public files without authentication and matched the local bytes.
- Updated the README, QR, release links and old release page. Kept the original preview files at their historical addresses. No production release or store submission.

## 2026-12-31 · Android 14 and mobile downloads

- Passed the same 45 device tests on Android 14. [Verified the GitHub APK](TEST_REPORT.md#android-14-verification) with no media permissions, a live stream, screen-off controls and widgets.
- Checked the public README on mobile Chromium. Tapping the text link and the button downloaded matching APKs. Verified all four build artifacts and 145 release dependencies.

## 2026-12-31 · YouTube Music and Audius

- Added YouTube Music as the initial online catalog. Kept Audius one tap away for listening, related tracks and artist-enabled originals. The same queue and home screen controls work with both.
- Migrated Room to version 4 so saved YouTube songs can show titles in airplane mode. Added expiry and opt-out cleanup. The app never stores search results as device recordings.
- Passed 101 JVM and 52 Android 14 tests. [Checked live playback and recovery](TEST_REPORT.md#two-online-catalogs-on-android-14), including a sign-in response and a listener-selected Audius search. Updated the [gallery](GALLERY.md#search-rediscover-and-replay).

## 2026-12-31 · Suna 1.0.0

- Fixed queue and title confirmations covering the mini-player. Checked that controls respond with the message visible. Added a manual update link to About Suna.
- Passed 101 JVM tests, 53 Android tests and 25 tooling tests. Verified YouTube Music playback with the display asleep, the transition to Audius, and offline playback of an artist-enabled download.
- Published the [signed GitHub APK](https://github.com/shresthashim/suna/releases/tag/v1.0.0). Verified updates from both previews across the Android 8.0, 9 and 14 test devices. [See the results](TEST_REPORT.md#suna-100-on-github).
- Checked the public download and checksum through both the versioned URL and the latest release redirect. Updated the README, archived release pages, QR codes and GitHub description.

## 2026-12-31 · Android download page

- Published [Suna on GitHub Pages](https://shresthashim.github.io/suna/) with a streaming guide, six widget previews, a captioned demo and the stable Android download. Linked it from the repository and README.
- [Checked the public deployment](TEST_REPORT.md#android-download-page) in three browser engines. Both mobile downloads matched the signed 1.0.0 APK. The [website guide](WEBSITE.md) covers previewing and publishing changes.

## 2026-12-31 · Kotlin core and contributor checks

- Split pure Kotlin matching, lyrics, sound processing and listening time into [the core module](ARCHITECTURE.md#where-to-make-a-change). Separated database queries from library state and playback timing from the service loop.
- Verified all 108 JVM tests and compared 53 Android tests before and after on both Android 8.0 and 14. [Results and limits](TEST_REPORT.md#kotlin-core-and-android-regression-checks) include device settings and the two summary files.
- Added the [contributor guide](../CONTRIBUTING.md), [developer tools index](../tools/README.md) and [private reporting instructions](../SECURITY.md).

## 2026-12-31 · Playback and library state

- Screens and widgets now receive read-only streams for playback, media access and transfer progress. [Follow a widget tap](ARCHITECTURE.md#resuming-a-paused-queue-from-a-widget) from the launcher to the shared player.
- Added a privacy regression that attempts to redeliver lyrics after online music is disabled. [Both hosted devices passed all 54 cases](TEST_REPORT.md#read-only-playback-and-library-state).
- Added an [on-demand profile collector](PERFORMANCE.md#collect-profiles-on-github) and separated the capture build from the previous startup rules.

## 2027-01-01 · Startup and playback profiles

- Regenerated both profiles from [the Android 14 journeys](https://github.com/shresthashim/suna/actions/runs/53014934026). The [profile comparison](PERFORMANCE.md#profile-refresh--1-january-2027) shows which earlier rules still applied and how the new files were checked.
- Added a read-only check for a candidate profile pair. The [local procedure](PERFORMANCE.md#reproduce-a-profile) includes the Android SDK version used on GitHub.

## 2027-01-01 · Device downloads and online search

- [Playback checkpoints](https://github.com/shresthashim/suna/pull/61) and [library transactions](https://github.com/shresthashim/suna/pull/62) now cover rapid restarts, missing queue items and failed playlist edits.
- The [search cache](https://github.com/shresthashim/suna/pull/63) restores loaded pages and list position. The same query and category share an in-flight call.
- [Save to Music](https://github.com/shresthashim/suna/pull/64) publishes the finished recording under Music/Suna. The [online song menu](https://github.com/shresthashim/suna/pull/65) offers a search for artist-enabled downloads. [Android checks](TEST_REPORT.md#online-search-and-device-downloads) cover file contents, access and playback with online music disabled.
- Recorded the [engineering review](ENGINEERING_REVIEW.md) and added core coverage, wrapper verification and a disposable emulator [update check](../tools/README.md#verify-a-signed-update).

## 2027-01-01 · Suna 1.1.0

- Published [1.1.0](https://github.com/shresthashim/suna/releases/tag/v1.1.0) from [0549832](https://github.com/shresthashim/suna/commit/054983226d31ef4599e1ee8b29ef347aff2661cb) as the latest stable GitHub APK. All six [mobile download links](TEST_REPORT.md#mobile-downloads-for-suna-110) delivered the signed file.
- Passed 151 JVM tests and 64 Android tests on each of five emulator images. The [signed updates](TEST_REPORT.md#android-playback-and-upgrades) kept an existing playlist on Android 8.0, 9, 10, 14 and 17. [Physical device checks](RELEASE.md) remain open.
- Verified a 24-bit, 96 kHz FLAC file after saving. Fixed the source label on devices where Android reports decoded PCM. A [live Audius transfer](TEST_REPORT.md#public-audius-transfer-on-android-14) also matched the original file and played from local storage.

## 2027-01-01 · Song options

- Kept the song and drag handle in view above the scrolling actions. Smaller windows let the song scroll too. Playback position updates no longer redraw every visible song row.
- Passed all 151 JVM tests and 65 instrumented tests on both [Android 8](https://github.com/shresthashim/suna/actions/runs/53128356279) and [Android 14](https://github.com/shresthashim/suna/actions/runs/53128353029). The new test opens the overflow button, scrolls to the final action and dismisses from two positions. The Android 14 capture left about 22% of the screen visible above the sheet. Check motion on a physical device before drawing conclusions about frame times.
- [Collected fresh launch and playback profiles](https://github.com/shresthashim/suna/actions/runs/53128671899) on Android 14 and checked all 1,693 startup rules and 2,348 combined rules against the matching APK.

## 2027-01-01 · Direct music downloads

- Added a download arrow and **Download audio** to YouTube Music. Save an offered Opus or M4A recording, or complete AAC frames when the source is segmented. Audius keeps its own Downloads filter and original files.
- The [clean build](https://github.com/shresthashim/suna/actions/runs/53134722505) passed 154 JVM tests, 47 repository checks, lint and artifact checks. All 75 Android tests passed on [each of five versions](TEST_REPORT.md#saving-youtube-music-audio).
- Checked [live transfers](TEST_REPORT.md#source-quality-and-live-transfers) with Creative Commons recordings. The Linux client preserved all 31,730 Opus packets. The Android 14 emulator played the saved Audius file. A separate YouTube request on the hosted emulator required sign-in, leaving live phone verification open.

## 2027-01-01 · Suna 1.2.0

- Merged [song gestures](https://github.com/shresthashim/suna/pull/70) and [YouTube Music downloads](https://github.com/shresthashim/suna/pull/71). Published [1.2.0](https://github.com/shresthashim/suna/releases/tag/v1.2.0) from [705f6b0](https://github.com/shresthashim/suna/commit/705f6b088424474204857f8fa1d32d114c1e9405) with the existing GitHub signing lineage.
- [Signed upgrades](TEST_REPORT.md#signed-updates-from-110) passed from 1.1.0 on Android 8.0, 9, 10, 14 and 17. All five runs reopened a saved playlist and displayed the online opt-in screen.
- Verified the [public APK and checksums](TEST_REPORT.md#mobile-downloads-for-suna-120) against the signed draft. Updated the README, website tour, release links, issue template and [download instructions](ONLINE.md#save-a-file-for-offline-listening).
- Published the [website update](https://github.com/shresthashim/suna/pull/72) and checked all seven [mobile download links](TEST_REPORT.md#mobile-downloads-for-suna-120) against the signed APK. Both QR codes led to the latest release. Verified the public project description and 20 topics on GitHub.

## 2027-01-01 · Suna 1.2.1

- Merged [parallel YouTube Music downloads](https://github.com/shresthashim/suna/pull/74). Two validated ranges feed a single Opus or M4A writer. A complete transfer remains available when the server or storage cannot support staging.
- Compared [three pairs of M4A downloads](TEST_REPORT.md#download-speed-and-audio-quality) on the same network. Median save time went from 16.804 s to 0.681 s. All six files matched. The [emulator suites](TEST_REPORT.md#parallel-downloads-on-android) passed 79 tests on five Android versions.
- Replaced stale [Android profiles](PERFORMANCE.md#suna-121-playback-profiles) and added an APK match check to the verification workflow.
- Published [1.2.1](https://github.com/shresthashim/suna/releases/tag/v1.2.1) after [signed upgrades from 1.2.0](TEST_REPORT.md#signed-updates-from-120) passed on all five versions. Checked the [public downloads](TEST_REPORT.md#mobile-downloads-for-suna-121) against the signed file.
- Published [the website and installation guides](https://github.com/shresthashim/suna/pull/75). [All seven mobile download links](TEST_REPORT.md#mobile-downloads-for-suna-121) delivered the same signed APK. Both QR codes, the five previous release pages and the live site passed their checks.

## 2027-01-01 · Suna 1.2.2

- Reproduced file refusals after **Save to Music**. [The download update](https://github.com/shresthashim/suna/pull/77) restores the single-request default, keeps parallel saves optional and asks before switching to AAC for the same recording.
- Checked [live transfers](TEST_REPORT.md#live-file-requests-and-aac) and [86 Android cases](TEST_REPORT.md#download-recovery-on-android) on five emulator versions. The Android 14 Audius check passed. The live YouTube request on the emulator required sign-in. Added [format and recovery screenshots](GALLERY.md#search-and-save-to-your-phone).
- Published [Suna 1.2.2](https://github.com/shresthashim/suna/releases/tag/v1.2.2) after [signed updates from 1.2.1](TEST_REPORT.md#signed-updates-from-121) passed on all five versions. Verified both [download routes](TEST_REPORT.md#mobile-downloads-for-suna-122) and refreshed the six historical release pages.
- Deployed [the updated website and guides](https://github.com/shresthashim/suna/pull/78). [Seven mobile downloads](TEST_REPORT.md#mobile-downloads-for-suna-122) matched the signed APK. Verified both QR codes, all seven public release pages and the live site in three browsers.

## 2027-01-02 · Recommendations, autoplay and transfer progress

- Added local recommendations, a Discover mix with up to three of 20 song languages, and optional [infinite autoplay](ONLINE.md#infinite-autoplay). The [Android gallery](GALLERY.md#discover-and-keep-listening) shows the new controls.
- Renamed the download switch to [Fast Download](ONLINE.md#download-speed), remembered both settings and added speed and time left. The full-file fallback resets the estimate.
- [Five emulator runs](TEST_REPORT.md#discovery-autoplay-and-transfers-on-android) passed 94 cases each. [Live checks](TEST_REPORT.md#live-music-and-file-checks) covered language searches, related music, playback and downloads. Refreshed the [startup and playback profiles](PERFORMANCE.md#suna-130-playback-profiles).
- [PR #80](https://github.com/shresthashim/suna/pull/80) merged the app changes. Published [Suna 1.3.0](https://github.com/shresthashim/suna/releases/tag/v1.3.0) after [signed upgrades from 1.2.2](TEST_REPORT.md#signed-updates-from-122) on five Android versions. Verified the public APK and updated all seven previous release pages.
- Deployed the [shorter hero, new previews and guides](https://github.com/shresthashim/suna/pull/81). Checked the [live website and seven mobile downloads](TEST_REPORT.md#mobile-downloads-for-suna-130), including both APK buttons and both release QR codes.

## 2027-01-02 · Daily mixes and background downloads

- Added independent daily stations for device music, YouTube Music and Audius. Added seven mood filters, language continuations and a compact Online tab after opt-in. Ranking stays local.
- Moved file saves into a user-started foreground service with a queue, Wi-Fi only, optional notifications and private recovery for interrupted Music saves. [Guide](ONLINE.md#manage-downloads)
- Added waveform seeking, animated timed lyrics, artwork-based contrast and swipes on both players. The visible waveform uses the audio already being decoded. Reduced background updates and bounded eligible image storage.
- [Android 14](https://github.com/shresthashim/suna/actions/runs/53272433676) checked cancellation through a progress notification and a real app process restart. A [separate CC0 test](https://github.com/shresthashim/suna/actions/runs/53269130530) streamed and sought through a recording before saving, checking the WAV and playing offline.
- Refreshed the [startup and playback profiles](PERFORMANCE.md#suna-140-playback-profiles). Measured [launch and library scrolling](PERFORMANCE.md#android-14-launch-and-scrolling) in a minified variant.
- Fixed clipped artist names on Home and in the grid. [Before](https://github.com/shresthashim/suna/actions/runs/53272403860) the fix, the square card lost 13 artist pixels on Android 14. [All five runs](TEST_REPORT.md#mixes-playback-and-downloads-on-android) passed 111 cases including the new comparison. Verified the [full screens](https://github.com/shresthashim/suna/actions/runs/53272789621) with sample music.
- The [final Android 14 screen-off run](https://github.com/shresthashim/suna/actions/runs/53272447706) checked 20 minutes of audio from a local video. The display stayed off through all 120 checks.
- Merged the [player and discovery changes](https://github.com/shresthashim/suna/pull/83) and [artist name fix](https://github.com/shresthashim/suna/pull/84). Published [Suna 1.4.0](https://github.com/shresthashim/suna/releases/tag/v1.4.0) after [signed updates from 1.3.0](TEST_REPORT.md#signed-updates-from-130) passed on five Android versions. Confirmed both public APK downloads and refreshed the eight earlier releases’ update links.
- Published the [Android gallery and install guide](https://github.com/shresthashim/suna/pull/85) and [deployed the website](https://github.com/shresthashim/suna/actions/runs/53275951945) with the original hero text. [Three browser engines and seven mobile downloads](TEST_REPORT.md#mobile-downloads-for-suna-140) passed against the public pages.
