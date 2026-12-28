# Application architecture

Suna uses a single Android application module with package boundaries. Application scope provides constructor dependencies. MediaStore, Room and Media3 have different responsibilities and lifetimes.

## Library

`data/Indexer` checks permissions at scan time. It queries each external audio/video volume using scoped URIs. On Android 11+ a saved version and generation skip unchanged volumes. Changed volumes use generation selection plus an ID-only reconciliation for deletions. A reset, partial video grant or manual refresh forces reconciliation. Older systems use throttled metadata reads. A document tree uses iterative traversal and reuses unchanged rows. The service never traverses an arbitrary filesystem path.

`SunaDatabase` separates cached source rows from overrides, history, bookmarks and playlists. Missing sources become unavailable without cascading deletes. An entry can appear once per playlist and any number of times in a queue. Query results go through visibility and duplicate filtering on a dispatcher outside the UI thread. User edits affect Suna's library only.

## Listening

`PlaybackService` owns one ExoPlayer and one MediaSession. `SessionLink` binds the client to that service. Trusted controllers may transport the queue but cannot replace media sources or override track policy. The player handles focus, noisy output and a local playback wake lock. A service-scoped engine publishes infrequent changes separately from time progress. A serialized writer saves queue order when it changes and stores playback position on periodic checkpoints and transitions.

The engine disables video and subtitle tracks whenever a surface is unavailable or listening mode is active. Audio keeps the same media item and position. The foreground service manages playback even if Android destroys the activity. Restoring a queue after a cold launch never autoplays it.

## Audio

The custom AudioSink stage accepts mono or stereo PCM16. Inert processing copies samples unchanged. A level meter can observe decoded samples without a system recording permission. Peaking filters have independent channel history, gain and stereo controls ramp, and a soft knee bounds boosted output. Track-level ReplayGain takes precedence over album gain. Without tags the level follower only attenuates. Unsupported PCM layouts bypass processing. Output quality and decoder selection depend on the device and route.

## Launcher integration

The three shortcuts are generic actions. The widget's non-exported receiver only accepts explicit, immutable pending intents created by Suna. The widget updates as the session changes, with periodic updates disabled. Host processes get a small cover copy for an active queue, never a URI grant. A user gesture can bind and wait for a cold restore. Placing or resizing the widget does not start a session. The launcher can keep showing its most recent view until Android requests a refresh.

## Video presentation

The clipped and scrolling preview uses a Media3 Compose PlayerSurface with a TextureView. Fullscreen and PiP use a SurfaceView for direct composition. Track selection requires an active foreground owner and a nonzero Android surface size. A departing owner releases its output, and only the last owner can clear the player surface. The fullscreen transition avoids animating the surface's alpha. A separate SubtitleView follows the player's cues and system caption style, with space for the transport controls.
