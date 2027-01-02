# Application architecture

Suna ships one Android application. The player and its Android integrations live in `:app`. Rules that can run on a plain JVM live in `:core`. A separate `:benchmark` APK drives the app for measurements.

```mermaid
flowchart LR
    bench[":benchmark"] -. "drives the profile and benchmark variants" .-> app[":app"]
    app -->|depends on| core[":core"]
```

## Where to make a change

| Concern | Start here | Ownership |
| --- | --- | --- |
| Matching, shuffle, timed lyrics | [Core domain](../core/src/main/kotlin/com/suna/player/domain) | Pure Kotlin functions operate on supplied values. |
| Sound, crossfade, listening time | [Core playback](../core/src/main/kotlin/com/suna/player/playback) | Processes samples or elapsed time. Callers supply the clock and manage persistence. |
| Library and playlists | [Catalog](../app/src/main/java/com/suna/player/data/Catalog.kt) | Combines settings with database results into [library snapshots](../app/src/main/java/com/suna/player/data/Library.kt). [Room entities](../app/src/main/java/com/suna/player/data/SunaDatabase.kt) describe storage. [LibraryDao](../app/src/main/java/com/suna/player/data/LibraryDao.kt) owns queries and transactions. |
| Playback and queue | [PlaybackService](../app/src/main/java/com/suna/player/playback/PlaybackService.kt) | Owns the Media3 session and [Engine](../app/src/main/java/com/suna/player/playback/Engine.kt). Screens and widgets observe the same [transport and clock](../app/src/main/java/com/suna/player/playback/Transport.kt). |
| Online providers | [MusicServices](../app/src/main/java/com/suna/player/online/MusicServices.kt) | Checks the online setting. Follow the [data sharing rules](ONLINE.md#what-leaves-the-phone) for every new request. |
| Audio downloads | [YouTube formats](../app/src/main/java/com/suna/player/online/YouTubeRecording.kt) and [file writer](../app/src/main/java/com/suna/player/data/OriginalStorage.kt) | Selects the requested recording and writes to an empty document or a pending MediaStore row. |
| Presentation | [Screens](../app/src/main/java/com/suna/player/ui), [design](../app/src/main/java/com/suna/player/design), [launcher](../app/src/main/java/com/suna/player/launcher) | Compose, shared visual components and Android launcher surfaces. |

[Suna](../app/src/main/java/com/suna/player/Suna.kt) wires application-scoped dependencies. Keep Android framework types, provider access, file permissions and lifecycle work in `:app`. The module boundary keeps `:core` free of Android, Room and Media3 dependencies even where the Kotlin packages share a name.

## State ownership

The service publishes the active engine through `Suna`. The engine keeps its mutable transport, clock and tag flows private. A player screen or a widget can subscribe to the same state and send a playback command. Only the engine publishes the resulting queue, progress and metadata. The clock still counts active subscribers so a lyrics widget can follow a song after the activity stops.

The same rule applies to scan results, storage access, spatial output and download progress. `Catalog` owns transient messages and online lyrics. It checks the online setting when accepting lyrics and clears the cached result when access is disabled. This also rejects a late response after opt-out.

### Resuming a paused queue from a widget

```mermaid
sequenceDiagram
    participant W as Widget
    participant S as PlaybackService
    participant E as Engine
    participant P as ExoPlayer
    W->>S: Bind with SessionLink
    opt Service starts on this request
        S->>E: Create engine and publish it through Suna
    end
    W->>E: Wait for queue restoration
    E-->>W: Current item available
    W->>E: Toggle playback
    E->>P: Play
    P-->>E: Playback events
    E-->>W: Transport shows playing
    W->>S: Release the temporary binding
```

[PlayerWidget](../app/src/main/java/com/suna/player/launcher/PlayerWidget.kt) opens this connection on a control tap. Placing or resizing the widget does not start playback. [WidgetPublisher](../app/src/main/java/com/suna/player/launcher/WidgetPublisher.kt) observes changes while the service is alive.

## Library

`data/Indexer` checks permissions at scan time. It queries each external audio/video volume using scoped URIs. On Android 11+ a saved version and generation skip unchanged volumes. Changed volumes use generation selection plus an ID-only reconciliation for deletions. A reset, partial video grant or manual refresh forces reconciliation. Older systems use throttled metadata reads. Android 8 through 10 lack the [genre column](https://developer.android.com/reference/android/provider/MediaStore.Audio.AudioColumns#GENRE). Suna queries [genre memberships](https://developer.android.com/reference/android/provider/MediaStore.Audio.Genres.Members) by volume, in genre ID order. The first label for a song wins. Missing genre tables leave cached labels intact. A document tree uses iterative traversal and reuses unchanged rows. The service never traverses an arbitrary filesystem path.

`SunaDatabase` separates cached source rows from overrides, history, bookmarks and playlists. Missing sources become unavailable without cascading deletes. An entry can appear once per playlist and any number of times in a queue. Query results go through visibility and duplicate filtering on a dispatcher outside the UI thread. User edits affect Suna's library only.

## Recommendations and language discovery

[SongPreferences](../app/src/main/java/com/suna/player/data/Recommendations.kt) ranks accessible music using artist affinity, genres, favorites and a daily tie break. Home builds the profile from device songs on a background dispatcher. A separate profile for Discover uses referenced YouTube songs. Turning history off removes play counts and listening dates from both rankings.

[DiscoverFeed](../app/src/main/java/com/suna/player/ui/DiscoverFeed.kt) starts on an explicit visit or picker action. [SongLanguage](../app/src/main/java/com/suna/player/online/LanguageMix.kt) maps stored codes to fixed public queries. At most three run concurrently, each with its own entry in a bounded five-minute cache. Failed requests leave successful pages intact. Returning results are interleaved in picker order. Suna removes repeated IDs and duplicate artist/title pairs, keeps tracks between 30 seconds and 15 minutes and shows up to 24 at first. At the end of the list it consumes the rest of the ranked results, then follows each service cursor. It keeps up to 360 recent candidates per language and anchors visible tracks by ID. Empty additions and unchanged cursors halt automatic paging. Mood changes use separate fixed phrases. Switching language tabs reranks in memory. Disabling online music cancels work and clears the pages and their cache.

[Daily mixes](../app/src/main/java/com/suna/player/data/DailyPicks.kt) partition known and less familiar songs by provider, favorites and the history setting. The local date seeds tie breaks. The device view uses the filtered library, including eligible music videos. Opening an online mix combines saved marks with a fresh pool of up to 90 tracks from that provider. YouTube mixes share the language search cache. Audius uses its own current chart. Ranking and playlist operations run locally.

## Online audio

[SearchCache](../app/src/main/java/com/suna/player/online/SearchCache.kt) uses the provider, category and trimmed, case-sensitive text as the key. The main dispatcher owns up to 12 recent searches, 1,200 results and four active requests. Tabs can rejoin pending work. Each entry keeps its loaded pages, next cursor and scroll position for five minutes from the first response, measured with elapsed real time. A successful response replaces the entry. A matching page can remain on screen during refresh or a temporary outage for up to 30 minutes from the first response. The first five minutes alone suppress another search. One retry after 600 ms covers connect failures, socket timeouts and HTTP 408, 500, 502, 503 and 504. The whole catalog operation retains its 20-second timeout. Clearing search or disabling online music cancels pending requests and clears the cache. The cache holds no audio or stream URLs.

The local index and its permissions exclude provider records. `Catalog` resolves references from an independent set derived from queues, playlist membership, favorites, bookmarks, lyrics and history while online music is enabled. `youtube:` and `audius:` identifiers cannot resolve to one another. Metadata for browsing stays in memory. [Room schema 4](../app/schemas/com.suna.player.data.SunaDatabase/4.json) adds an initially empty table for titles, artists, albums and durations of referenced YouTube tracks. The cache drops labels when a reference goes away, the clock moves before the fetch date, 28 days pass or the preference is disabled. Audius labels, cover keys, searches and access decisions remain transient.

[MusicServices](../app/src/main/java/com/suna/player/online/MusicServices.kt) dispatches each explicit action to one provider. YouTube Music opens first. Audius is a separate tab. A pasted HTTPS link is reduced to a public ID or path. The sign-in and unavailable states let the listener open a song externally or request an Audius search with the online recording’s title and artist. A query never crosses services on a tab change.

[Source selection](../app/src/main/java/com/suna/player/playback/SunaSources.kt) passes local content URIs through unchanged. `online/Routes` builds Audius HTTPS endpoints from validated IDs and rejects gated, unlisted and malformed results. [MusicPlayback](../app/src/main/java/com/suna/player/online/MusicPlayback.kt) checks playability and selects the public audio rendition of a finite HLS playlist. It validates HTTPS hosts, segment paths, lengths and durations. The Media3 HLS loader sees only internal segment IDs. An in-memory cache holds up to three short-lived playlists. Access checks cover loads, seeks and transitions. Explicit sign-in requests and access denials end the attempt. An unavailable recording follows the bounded queue recovery path.

Disabling access cancels discovery and playback requests, clears session state and removes online queue items without deleting saved playlist entries.

Search covers share a bounded memory cache and per-key locks. Only a visible online row passes a remote image key. [CoverDisk](../app/src/main/java/com/suna/player/design/CoverDisk.kt) saves eligible YouTube thumbnails in private cache storage, under a digest of the recording ID. Positive explicit HTTP freshness is required. Suna subtracts the response age, caps freshness at seven days, rejects private and no-store responses, and limits storage to 256 files and 16 MiB. A session counter protects against late writes after opt-out. Lists decode a smaller image than the full player. Audius artwork remains in the session. Only changed, referenced YouTube details reach the label writer. A restored queue stays paused without contacting a service. Playback of a restored stream can resolve metadata for that item. The lyric lookup uses the online recording’s title and primary artist only after an explicit request. Local sidecars and embedded words win. The player and widget share the existing playback clock.

### Background saves

[DownloadQueue](../app/src/main/java/com/suna/player/downloads/DownloadQueue.kt) owns the transfers independently of the Compose dialog. It accepts at most 50 pending recordings. It checks provider identity and rejects an ID already in progress. A private [data sync foreground service](../app/src/main/java/com/suna/player/downloads/DownloadService.kt) runs a single writer, updates the notification at most once a second, and stops when no queued work remains. UI progress is conflated and sampled at most every 150 ms. A batch uses the same checked path as one save. The queue asks for a library scan when the last writer leaves.

Only a listener action starts work. While the Wi-Fi preference is active, Suna checks the default network and watches changes during a transfer. Waiting files can restart when the manager is visible on Wi-Fi. [Android background time limits](https://developer.android.com/develop/background-work/services/fgs/timeout) interrupt pending work safely. No boot receiver, second media session or scheduled retry is involved.

[DownloadJournal](../app/src/main/java/com/suna/player/downloads/DownloadJournal.kt) serializes pending Music saves atomically in no-backup storage. Each retains a service ID, format, time queued and Fast Download choice. YouTube labels expire after 28 days. Only YouTube entries carry display labels. Pending work returns paused after a restart. Document grants, partial data and remote addresses never enter the journal. The storage writer and cancellation race for one atomic claim before publication. A completed commit wins over a late pause. The manager keeps recent receipts and failures in memory. Clearing those rows leaves published files alone.

### Format and transfer checks

[YouTubeAudio](../app/src/main/java/com/suna/player/online/YouTubeAudio.kt) selects audio for the requested recording ID. It offers the highest available bitrate per direct format within the file size limit and prefers stereo or mono Opus at 96 kbps or above. Direct saves default to one GET. The transfer resolves a fresh source after confirmation. The recording’s duration takes precedence over cached search metadata. Temporary URLs never enter saved state, the library or the playback queue.

A direct M4A keeps its original bytes. When the player also advertises a valid playlist address, the format picker includes AAC without probing the segments. A segmented-only recording requires a playlist check before the picker opens. Saving AAC checks the fresh audio rendition for a finite, unencrypted track with matching duration. [AdtsWriter](../app/src/main/java/com/suna/player/online/AdtsWriter.kt) strips timed ID3 tags, validates frame lengths and configuration and compares the sample count with the playlist duration before publishing. A difference over 500 ms aborts the save.

[DownloadFailure](../app/src/main/java/com/suna/player/downloads/DownloadFailure.kt) distinguishes a rejected file from an unavailable recording or a storage error. When one file changes, fails validation or returns HTTP 403, 404 or 410, the dialog can offer an untried format for the same recording. It prefers AAC if present. Every new attempt requires confirmation and a fresh destination. The app never tries another service automatically.

[WebmAudio](../app/src/main/java/com/suna/player/online/WebmAudio.kt) uses Media3 to read a single WebM Opus track sequentially. [OpusFile](../app/src/main/java/com/suna/player/online/OpusFile.kt) puts the encoded packets into [Ogg pages](https://www.rfc-editor.org/rfc/rfc7845.html) with title and artist tags, pre-skip, final discard padding and a checksum per page. The input and saved file have independent 256 MiB limits. Only the container changes. The test fixture checks every packet and the final sample position.

With **Fast Download** enabled, [AudioRanges](../app/src/main/java/com/suna/player/online/AudioRanges.kt) splits a direct recording of known size (256 KiB through 256 MiB) into two disjoint ranges. Both workers use 32 KiB buffers and write at explicit offsets in one private file that closes and deletes automatically. Staging requires free space for twice the source size plus 16 MiB. Small files, unknown sizes and insufficient space take the single-request path. The switch defaults to off, persists in DataStore and applies only to eligible formats.

[DownloadMeter](../app/src/main/java/com/suna/player/downloads/DownloadMeter.kt) measures the cumulative source byte count against elapsed real time. It takes samples at least 500 ms apart, smooths bursts, discards the previous speed on a full retry and rounds remaining seconds up. Missing totals suppress the estimate. The dialog replaces stale readings with a waiting message after five seconds without progress.

Both responses must carry HTTP 206, the exact requested offsets and total, the expected media type and no compression. Suna checks each body length and [compares validators](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.3.7.3). It requires matching strong entity tags. If both tags are absent, Suna accepts matching [Last-Modified dates](https://www.rfc-editor.org/rfc/rfc9110.html#section-8.8.2.2) only when each precedes its response date by at least 60 seconds. That margin is a conservative choice for clock differences. A single progress counter combines the reads. Only after both pass does the existing sequential writer read the file from the beginning.

A failed range check, rejected partial request, interrupted range read or HTTP 5xx can trigger one fresh player request and one ordinary transfer before writing. The recording ID, format, known size and host checks apply again. A sign-in request, rate limit, failed full retry, opt-out or cancellation stops the transfer. Suna disconnects cancelled requests and never retries a destination write.

An Audius download has separate checks for stream access, public download availability, membership conditions, file format and size. [Original](../app/src/main/java/com/suna/player/online/Original.kt) checks access again at transfer time. For a generic binary response only a known audio suffix can suggest a format. A bounded signature check precedes writing, and the exact input bytes are retained.

[OriginalStorage](../app/src/main/java/com/suna/player/data/OriginalStorage.kt) writes to an empty picker document or inserts a pending MediaStore row in `Music/Suna` on Android 10 and later. Only a completed transfer is published. On cancellation the writer owns cleanup, including when the HTTP read outlives its caller. Android can grant [access to files the app owns](https://developer.android.com/training/data-storage/shared/media#own_files) independently of library permission. A fresh query restricts that path to published audio in the destination directory owned by Suna. The same URI selection applies to indexing, restored queues and playback.

Android’s [FLAC extractor](https://android.googlesource.com/platform/frameworks/av/+/c79ef4d/media/extractors/flac/FLACExtractor.cpp#547) can expose decoded samples as `audio/raw`. For both FLAC and raw audio, [AudioQuality](../app/src/main/java/com/suna/player/data/AudioQuality.kt) checks the first 42 bytes for the native FLAC marker and a valid [STREAMINFO block](https://www.rfc-editor.org/rfc/rfc9639.html#section-8.2). It reports FLAC and its source precision only when the block sizes are valid and the sample rate and channel count agree with Android. This keeps the [receipt](ONLINE.md#save-a-file-for-offline-listening) accurate even when Android decodes the file to PCM.

For a RIFF/WAVE signature, Suna scans up to 64 KiB for the format chunk and checks the sample rate, channel count and byte layout. For extended integer PCM it reads [valid bits per sample](https://learn.microsoft.com/en-us/windows/win32/api/mmreg/ns-mmreg-waveformatextensible). A 32-bit container can carry 24 bits of audio.

## Listening

`PlaybackService` owns one ExoPlayer and one MediaSession. `SessionLink` binds the client to that service. Trusted controllers may transport the queue but cannot replace media sources or override track policy. The player handles focus, noisy output and a local playback wake lock. A service-scoped engine publishes infrequent changes separately from time progress. A serialized writer saves queue order when it changes and stores playback position on periodic checkpoints and transitions.

On Android 11 only, the media notification controller omits `COMMAND_GET_TIMELINE`. [Media3 uses this command](https://developer.android.com/jetpack/androidx/releases/media3) to decide whether to mirror a playlist into the platform session. Android 11’s Bluetooth service could read that list while it was being cleared. Suna registers the session at service creation on this version so the same policy applies on a restart. The current track, transport commands and Suna’s own queue remain available. The [device test](../app/src/androidTest/java/com/suna/player/EngineTest.kt) checks both sides of this boundary.

The engine disables video and subtitle tracks whenever a surface is unavailable or listening mode is active. Audio keeps the same media item and position. The foreground service manages playback even if Android destroys the activity. Restoring a queue after a cold launch never autoplays it.

When the player finds a video without playable audio, Listen or background playback pauses. In Watch, opening fullscreen can briefly leave the video without a surface. The engine gives the new surface 600 ms to appear, then checks the current tracks and screen again. If there is still no picture or sound, it pauses until the viewer chooses Play. Attaching a surface, changing tracks or pressing Pause cancels the pending check.

[VideoDecoders](../app/src/main/java/com/suna/player/playback/VideoDecoders.kt) keeps Android's decoder order by default. If an active video decoder fails after initialization, the player can prepare the current item once with that decoder excluded. This needs a valid surface, an identified decoder and a different candidate for the same format. Audio, secure and tunneled queries keep the platform list. The player leaves play intent and queue untouched. The exclusion expires at the next item. A second failure goes through normal error handling.

## Audio

[Waveform](../app/src/main/java/com/suna/player/playback/Waveform.kt) samples sparse absolute PCM16 peaks into 96 atomic bins while Now Playing is visible. It uses Media3 source offsets and duration to place decoded samples. Unknown durations and unsupported formats retain the seek control without a measured envelope. The player clock reads it, so no extra decoder or drawing timer runs. Media3 uses network wake mode only for an active online source. With no visible activity, timing subscriber or loop, the normal background clock interval is two seconds. Deadlines and fades still take priority.

The custom AudioSink stage accepts mono or stereo PCM16. Inert processing copies samples unchanged. A level meter can observe decoded samples without a system recording permission. Peaking filters have independent channel history, gain and stereo controls ramp, and a soft knee bounds boosted output. Track-level ReplayGain takes precedence over album gain. Without tags the level follower only attenuates. Unsupported PCM layouts bypass processing. Output quality and decoder selection depend on the device and route.

## Launcher integration

Six private [widget providers](../app/src/main/AndroidManifest.xml) share one [renderer](../app/src/main/java/com/suna/player/launcher/WidgetViews.kt) and one [publisher](../app/src/main/java/com/suna/player/launcher/WidgetPublisher.kt). Minimal keeps the original `PlayerWidget` component so launchers can retain earlier pins. The Settings gallery uses the same layouts with click intents disabled. The launcher receives small cover copies and the text needed for the selected style. It receives no media URI grant. The three existing shortcuts remain generic destinations.

The publisher observes the current item and transport state while a player widget is installed. Artwork observes the saved favorite state. A heart tap carries the expected item in an immutable intent so a late tap cannot mark a different song. Lyrics prefers an imported file, falls back to embedded text and follows the existing player clock. When the active line changes it sends a text-only update. Locking the screen or enabling Battery Saver suspends line tracking. A launcher can keep the last view until Android requests a refresh.

Quick mix shares one source preference across pins. At playback time, a fresh library snapshot checks permissions, hidden items, filters and available volumes. A saved playlist keeps its own order and skips missing entries. The [Daily mix rule](../app/src/main/java/com/suna/player/data/QuickMix.kt) is shared with Home. An unavailable selection never substitutes a different playlist.

All six providers disable periodic updates. Only an explicit user action can connect to the playback service. Placement and resize events redraw the requested layout without starting music. See Android’s [widget sizing](https://developer.android.com/develop/ui/views/appwidgets/layouts), [pinning](https://developer.android.com/develop/ui/views/appwidgets/discoverability) and [update guidance](https://developer.android.com/develop/ui/views/appwidgets/advanced).

## Video presentation

The clipped and scrolling preview uses a Media3 Compose PlayerSurface with a TextureView. Fullscreen and PiP use a SurfaceView for direct composition. Track selection requires an active foreground owner and a nonzero Android surface size. A departing owner releases its output, and only the last owner can clear the player surface. The fullscreen transition avoids animating the surface's alpha. A separate SubtitleView follows the player's cues and system caption style, with space for the transport controls.

Fullscreen keeps the chosen phone orientation separate from the temporary control lock. Unlocking reapplies the choice. Leaving fullscreen restores the activity’s previous request. In multi-window mode, and on Android 16 or later with a smallest width of at least 600 dp, the system controls rotation. The [player](../app/src/main/java/com/suna/player/ui/Video.kt) hides the rotate action there and still locks its own gestures and controls.

## Song transitions

Crossfade is off initially. A single Media3 AudioSink receives a configuration for the next song before draining a compatible gapless stream. The custom processor retains at most the requested one to four seconds plus a quarter-second tolerance from the outgoing PCM. When the queued identity, sample rate and channel layout match the next configuration, the processor combines that tail with the opening frames of the next song. Complementary smoothstep weights sum to one. No second player, audio focus request or background decoder is involved.

A missing or incompatible successor drains the tail normally. A seek discards obsolete audio. An overlap requires known song lengths, mono or stereo PCM16 at 8–48 kHz, normal speed and pitch, different media identities and sufficient duration. Short clips, videos, single-track repeat, loops, timers, battery saver and volume fades exclude the effect. Suna asks a compressed-audio decoder for PCM16 when the [source format](https://developer.android.com/reference/androidx/media3/common/Format#pcmEncoding) has standard or unspecified precision. This keeps the EQ, level meter and ReplayGain available on common songs. On Android 10 and later, Media3 may use [float output](https://developer.android.com/reference/androidx/media3/exoplayer/audio/DefaultAudioSink.Builder#setEnableFloatOutput(boolean)) for eligible high-resolution input, bypassing the PCM16 processor. Android 8 and 9 use integer output because the OMX MP3 decoder crashed when changing formats on both versions. Android and the output route determine the final precision.

On some OMX decoders, the stream offset advances before the final MP3 buffer arrives. When that advance exactly matches the outgoing duration and a selected overlap has retained audio, Suna waits at most one accepted buffer before forwarding the clock discontinuity. A new format synchronizes immediately and a seek cancels the pending change. This lets the sink drain the tail at the old rate when the next song has a different sample rate.

## Spatial output

On Android 12L and later, Suna opts into Android's spatial audio behavior only when the listener enables it. The operating system determines support for a recording and output route. Android 8 through 12 can expose a legacy headphone virtualizer on the player's audio session. Querying and applying effects happens off the main thread. Changes to the route, enabled state or session release the previous effect.

## Service scheduling and persistence

The engine passes monotonic timestamps to [ListeningCounter](../core/src/main/kotlin/com/suna/player/playback/ListeningCounter.kt). It writes whole seconds every 15 seconds of listening or when playback stops or changes tracks. Fractions carry across a pause. A new queue occurrence starts a new count, even for the same URI. Turning off history discards uncommitted time. [Timing](../app/src/main/java/com/suna/player/playback/Timing.kt) chooses the next wakeup and combines track and sleep fades using the lowest active gain.

Playback time advances on the service looper. When paused with no deadline, the progress coroutine waits for an event. Playing uses 300 ms foreground and 1,000 ms background or saver intervals. A fade or approaching loop end temporarily requests a shorter interval. Media3 retains control of audio focus and decoder timing. A failed item's delayed skip checks the same error, selection and play intent before continuing.

A playlist change invalidates the queue view. Metadata updates avoid scanning the timeline. Reordering preserves the current Media3 item even if two queue entries share the same URI.

### Restarting the playback service

[PlaybackWriter](../app/src/main/java/com/suna/player/playback/PlaybackWriter.kt) lives as long as the application process. It writes to Room off the main thread, keeping the latest queue and one resume position per changed URI. A service restart, a long recording’s resume lookup and a cold widget refresh wait for already submitted work. Cancelling one reader leaves the save running.

If a transaction fails, the writer merges the pending changes and retries once after 250 ms. A newer seek or an explicit queue clear wins. A second failure reports the problem and keeps the changes in memory until another save. A restart in the same process can use that queue. Android can still discard unwritten changes by ending the process.

[LibraryDao](../app/src/main/java/com/suna/player/data/LibraryDao.kt) reads the playback state and queue in one transaction. [Restoration](../app/src/main/java/com/suna/player/playback/QueueOrder.kt) checks saved ranks against the accessible library. When a missing file shifts an index, the next checkpoint rewrites both the queue ranks and the position. An unavailable current file cannot give its playhead to another song. A restore with no available items leaves the previous playhead intact. Explicitly clearing the queue still clears the saved rows.

### Queue order during shuffle

[Media3 shuffle](https://developer.android.com/media/media3/exoplayer/playlists#shuffle-mode) uses a permutation of the original playlist indexes. The session keeps both orders. The queue displays the active sequence and maps taps and removals back to original indexes. Dragging during shuffle changes the permutation. Switching shuffle off returns to the underlying list without reopening the current file.

For a new shuffled queue, the first displayed item is the first one played. Choosing **Play next** inserts a contiguous block after the current occurrence in both orders. Appending adds to the end. Indexes distinguish multiple copies of a recording. These changes leave any saved playlist intact.

[Room schema 2](../app/schemas/com.suna.player.data.SunaDatabase/2.json) adds a nullable shuffle rank to each saved queue row. On restore, rank gaps left by missing files are harmless. A version 1 session kept the shuffle flag only, so its first launch after the upgrade generates an order beginning with the current track. The [migration test](../app/src/androidTest/java/com/suna/player/MigrationTest.kt) uses the original schema and checks positions and repeated entries.

### Infinite autoplay

[AutoplayQueue](../app/src/main/java/com/suna/player/playback/AutoplayQueue.kt) belongs to the service. It coalesces Media3 callbacks, checks the actual play order and waits for the last song to be playing before requesting one more. It rechecks the current occurrence, settings and outstanding manual edits before appending. Media3 alone handles the transition. The extension never calls play or seek. A paused restore, ordinary video, loop, repeat or end-of-track timer cannot start an extension.

[AutoplayRadio](../app/src/main/java/com/suna/player/playback/AutoplayRadio.kt) draws from a fresh permission-filtered device snapshot or the playing provider’s related results. It excludes the current song and prefers tracks outside the last 24. Small collections recycle the least recent alternative. A unique item tag identifies the suggested occurrence. A manual addition withdraws it and a manual move adopts it. Checkpoints exclude the unplayed tail and its shuffle rank until the transition. Only generated history is trimmed after 24 played suggestions in a session. User entries are preserved.

### Replacing one version

[Versions](../app/src/main/java/com/suna/player/data/Versions.kt) matches the normalized title and artist after stripping recognized suffixes. It never crosses the device and online catalogs. For a streaming recording, an explicit action queries the original provider title. An unrecognized or unavailable version can yield no matches.

The player validates the expected index and media ID and rejects replacement while another queue mutation is pending. It snapshots the shuffle traversal, replaces only that element, restores the order, seeks and checkpoints. Durations must both be known and within two seconds to carry the playhead over. Matching length is a convenience and cannot guarantee synchronized recordings.

## Scope changes and document results

Access comes from current Android grants. On resume, Suna checks active volumes, persisted tree grants and Android's selected-video set. The last case needs an ID query even on otherwise unchanged volumes. An in-memory filter sits in front of cached UI rows. Service restore, playlist export and backup independently recheck access. Losing a source removes its entries from a running queue. Personal marks and playlist membership stay in Room.

The playback service listens for [storage volume changes](https://developer.android.com/reference/android/os/storage/StorageManager.StorageVolumeCallback) while it owns a player, including with the screen off. On Android 8 through 10 it uses the system's [eject broadcast](https://developer.android.com/reference/android/content/Intent#ACTION_MEDIA_EJECT). It pauses and stops the player if the current file belongs to the departing drive. Otherwise it leaves the current file playing. It removes unavailable entries from the queue immediately, then refreshes the index after the mount changes. Android can finish indexing after the mount notification while the foreground observer is stopped. A drive event schedules another check on the next foreground transition, even inside the legacy scan throttle. A document grant can outlast the drive. Suna compares external-storage folder IDs with the UUIDs of mounted and read-only volumes while preserving the saved folder selection.

A card can return with new MediaStore IDs. Suna [matches saved card entries](../app/src/main/java/com/suna/player/data/CardFiles.kt) by volume, folder, filename, media type, byte count, modification time and duration. Android 8 and 9 include the drive ID in the folder. Later versions use a separate volume. One missing saved row must match one readable row with no existing personal data. Room moves the references inside the scan transaction, preserving playlist order and any saved queue ranks. This leaves the current session alone. Missing metadata, an edit or an ambiguous match can leave the old entry unavailable.

Duplicate suggestions use filename and size. Hiding an overlapping entry additionally requires a known local volume, exact folder, filename and byte count. Both original identifiers still resolve for playlists and queues. Ambiguous paths across drives stay separate and an M3U import cannot choose between them.

A picker request captures its media or playlist identity before leaving Suna. A saved state handle retains the pending result across Android process death. Only the original recording can receive a lyrics file. Subtitles are session-specific, so changing videos cancels attachment. The Android picker receives a local-only hint. Third-party document providers control how they implement the hint.

## Playlist editing

The add screen keeps a draft on the navigation stack in the activity ViewModel. Selections survive filtering, visiting the player and activity recreation. An unsaved draft is discarded on back or process death. Large selections stay out of the system state bundle.

Reordering identifies both endpoints by URI and passes the visible set to Room. One transaction maps the new order onto the same ranks, skipping hidden and unavailable members. This changes only the affected span of the playlist. The playing queue is a separate snapshot.

For a bulk removal, [LibraryDao](../app/src/main/java/com/suna/player/data/LibraryDao.kt) sends up to 400 recording IDs per SQL statement and commits all batches in one transaction. Failure in a later batch rolls back the whole selection. Remaining entries keep their original ranks.

[Song radio and suggestions](../app/src/main/java/com/suna/player/data/Recommendations.kt) rank accessible local media on a worker dispatcher. Radio scores shared albums, artists, genres and playlist membership. A shared folder is a fallback when there are no stronger matches. The picker groups the reasons and remaining rows in a single update to avoid moving the first visible row. Listening history controls recency as an input.

[Import review](../app/src/main/java/com/suna/player/data/Transfers.kt) accepts up to 20,000 entries. M3U paths resolve against current device IDs, folders and file names. CSV and TSV headers select title and artist columns. A choice maps a row index to an accessible local URI. Saving re-evaluates eligibility and keeps the first occurrence of each recording. Paths from the file never authorize a read or network request.

## Portable library backup

A version 1 JSON backup contains accessible file identities, personal marks, imported lyrics, bookmark times and ordered playlists. Optional position and day fields allow earlier archives to load. Suna keeps the higher listening total for each day on restore. Recents, grants, covers, settings and recordings stay outside the archive. Backups are plain text. Keep private exports in a trusted location.

[DocumentBuffer](../app/src/main/java/com/suna/player/data/DocumentBuffer.kt) enforces the 16 MiB limit on encoded bytes in both directions. Invalid UTF-8 stops a restore before any data is written. After confirmation, a first pass validates the entire document and keeps only file identities. This allows playlists to precede media without retaining every playlist, bookmark and lyric in memory.

Suna rechecks the current grants. [Matching](../app/src/main/java/com/suna/player/data/BackupMatching.kt) accepts a stored URI only when folder, filename and byte count still agree. For a moved file, those three fields must identify exactly one entry on each side. Two old files cannot compete for one recording. Unmatched entries are skipped and Suna never opens an archive URI.

A second pass reads the same in-memory document and applies the matches in one Room transaction. A failed write rolls back the entire import. Restoring creates new playlists, so repeating a restore can create multiple playlists with the same name.

## Returning to Watch

Enabling a video track can force a seek if Media3 has already discarded the previous keyframe. That seek can stall audio. Suna asks Media3 to keep the current keyframe in the encoded buffer when space permits, with no additional fixed back buffer. Size takes priority for local playback. This retains compressed data only. Listen still drops the surface and disables the video decoder.

The preview releases its output when the replacement artwork enters the composition. On the return trip, a cached thumbnail covers the output until Media3 reports the first picture. A long keyframe interval can still delay the picture. Memory pressure, a seek or a different extractor can require loading the source again.

## Power, focus and routing

The service combines the **Always save battery** choice with Android Battery Saver. A process-local receiver reads the current system setting on changes. The manual choice survives system changes. Either setting pauses metering and new song overlaps and reduces visible progress updates to once a second. Loop and sleep deadlines remain active. Memory callbacks trim the artwork cache by half under foreground pressure or empty it when hidden. Visible artwork holds separate references.

Android and ExoPlayer negotiate focus and pause for noisy output changes. While temporary loss suppresses playback, the player offers Pause to cancel automatic resume. **Stay paused after interruptions** cancels the resume request immediately. The widget, mini player and full player follow the same pending state.

The sink forwards to Media3's standard AudioTrack provider. Routing callbacks trigger off-thread reads of this player's actual output. With no active route on API 33 or later, Android can predict the media devices. A headset profile applies only to a headphone or Bluetooth audio route. With multiple reported outputs, every output must qualify. Unknown routes use the regular settings. Device names remain in memory.

Bluetooth A2DP covers headphones and speakers. Suna cannot reliably distinguish the two without extra information. On older versions the app can see only one active route and may have to wait for playback to start. Android owns the output switcher and available devices.

## Folder changes and history

Android can notify MediaStore without notifying a document tree for the same folder. A local media change marks external-storage trees for a debounced refresh. On Android 11 and newer the scanner also compares the volume generation when the app returns to the foreground. The generation is only a change signal. File reads still use the granted tree. If a provider returns a partial loading cursor, the previous listing survives until a complete read.

Hiding a known overlap in merged mode also hides its other accessible paths. A copy with the same name and length on another drive remains independent. Restoring the original mark in Settings makes the item visible again.

[Room schema 3](../app/schemas/com.suna.player.data.SunaDatabase/3.json) adds a DayTrack table keyed by local date and URI. Existing daily totals remain separate and cannot reconstruct prior track lists. Per-recording totals require both history and the explicit day replay preference. Retention trims dates before today minus 89 days. A recording can be replayed only while its source is accessible. Per-recording daily rows do not enter the portable backup.

History, queue and resume points are separate choices. The service resets its in-memory listening interval when the history setting changes or history is cleared. Room checks the history revision inside the write transaction so an old queued update cannot repopulate a cleared day. The search term write checks the preference within the DataStore edit. With resume off, the queue still persists at position zero and no new per-file point is saved.
