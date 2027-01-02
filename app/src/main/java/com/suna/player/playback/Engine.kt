package com.suna.player.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.annotation.OptIn
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.domain.resumeAt
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlin.math.min

@OptIn(UnstableApi::class)
fun Item.playable(subtitles: List<MediaItem.SubtitleConfiguration> = emptyList()): MediaItem {
    require(online || uri.startsWith("content://"))
    require(subtitles.all { it.uri.scheme == "content" })
    return MediaItem.Builder().setMediaId(uri).setUri(uri).setTag(this)
        .apply {
            if (online) setMimeType(if (media.source == YOUTUBE) MimeTypes.APPLICATION_M3U8 else MimeTypes.AUDIO_MPEG)
        }
        .setSubtitleConfigurations(subtitles)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
            .setMediaType(if (video) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsPlayable(true).build()).build()
}

/** One instance per service. All player calls are confined to the main application looper. */
@OptIn(UnstableApi::class)
class Engine(private val app: Suna) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val catalog = app.catalog
    private val dao = catalog.dao
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val output = OutputRoutes(audio)
    val spatial = SpatialAudio(app, audio)
    val pipeline = AudioPipeline()
    private val _tags = MutableStateFlow(Tags())
    val tags = _tags.asStateFlow()
    private val decoders = VideoDecoders()
    val player = ExoPlayer.Builder(app, pipeline.renderers(app, output).setMediaCodecSelector(decoders))
        .setMediaSourceFactory(playbackSources(app))
        // Preserve the current sync sample in the encoded buffer when it fits. Re-enabling
        // video can then attach at the audio position without a seek that resets both streams.
        .setLoadControl(DefaultLoadControl.Builder()
            .setBackBuffer(0, true)
            .setPrioritizeTimeOverSizeThresholdsForLocalPlayback(false)
            .build())
        .setAudioAttributes(mediaAttributes(false), true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()
    private val _transport = MutableStateFlow(Transport(systemSaver = power.isPowerSaveMode))
    val transport = _transport.asStateFlow()
    private val _clock = MutableStateFlow(Clock())
    val clock = _clock.asStateFlow()
    private val state get() = transport.value
    private val snapshots = app.playbackWriter
    private var settings = Options()
    private val surfaces = mutableSetOf<Any>()
    private val meters = mutableSetOf<Any>()
    private val waveforms = mutableSetOf<Any>()
    private var networkWake = false
    private var foreground = false
    private var initialized = false
    private val restored = CompletableDeferred<Unit>()

    suspend fun awaitRestored() = restored.await()
    internal suspend fun awaitSelection() = operation?.join()
    private var selection = 0
    private var failures = 0
    private val listening = ListeningCounter()
    private var lastSave = 0L
    private var fadeStart = 0L
    private val timingChanges = Channel<Unit>(Channel.CONFLATED)
    private var queueChanged = false
    private var restoredRanksChanged = false
    private var operation: Job? = null
    private var additions: Job? = null
    private var recovery: Job? = null
    private var surfaceWait: Job? = null
    private val automatic = AutoplayQueue(scope, player, { state }, { app.settings.values.value ?: settings },
        { operation?.isActive == true || additions?.isActive == true }, app::autoplaySong)
    internal val autoplayStatus get() = automatic.status
    private val powerChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Query the system so a broadcast never supplies the policy.
            updateSystemSaver()
        }
    }
    private val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = output.refresh()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = output.refresh()
    }

    private val drives = app.observeDrives(::eject, catalog::driveChanged)

    init {
        player.addListener(this)
        ContextCompat.registerReceiver(app, powerChanges, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        updateSystemSaver()
        audio.registerAudioDeviceCallback(devices, null)
        scope.launch {
            // A restored queue may lack titles. Never contact a provider just to render a
            // widget or a paused queue. Refresh the active label when playback really starts.
            transport.map { state -> state.current?.takeIf { state.playing && it.needsDetails }?.uri }
                .distinctUntilChanged().collectLatest { uri ->
                    if (uri == null || !app.onlineEnabled) return@collectLatest
                    try {
                        val result = catalog.detailsFor(uri)
                            ?: withTimeoutOrNull(15_000) { app.music.details(listOf(uri)).singleOrNull() }
                            ?: return@collectLatest
                        val current = state.current ?: return@collectLatest
                        if (!app.onlineEnabled || uri != current.uri || !current.needsDetails) return@collectLatest
                        catalog.rememberDetails(listOf(result))
                        player.replaceMediaItem(player.currentMediaItemIndex, Item(result.item.media, current.mark).playable())
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // A missing title or cover must never interrupt the audio.
                    }
                }
        }
        scope.launch {
            output.routes.collect { route ->
                _transport.value = state.copy(route = route)
                updateSound()
                spatial.update(player.audioSessionId, settings[Pref.spatial], route.headphones, force = true)
            }
        }
        scope.launch {
            app.settings.values.filterNotNull().collect {
                if (settings[Pref.history] != it[Pref.history]) resetHistoryClock()
                else if (settings[Pref.dailyReplay] != it[Pref.dailyReplay]) record(force = true)
                settings = it
                if (!it[Pref.online]) {
                    if (state.current?.online == true) {
                        player.pause()
                        player.stop()
                    }
                    reconcileAccess("Online playback is off. Your playlists are saved.") { !it.online }
                }
                applySettings()
                automatic.changed()
            }
        }
        scope.launch {
            try {
                restore()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                catalog.report("The last queue couldn't be restored")
            } finally {
                initialized = true
                restored.complete(Unit)
            }
        }
        scope.launch {
            catalog.indexer.grants.filterNotNull().collect { allowed ->
                // Permission changes while the app is in use must also reach the service and widget.
                if (initialized) reconcileAccess { if (it.online) app.onlineEnabled else allowed.allows(it) }
            }
        }
        scope.launch {
            while (isActive) {
                tick()
                val wait = state.tickInterval(SystemClock.elapsedRealtime(), foreground, state.savingPower(settings),
                    player.currentPosition, player.duration, player.playbackParameters.speed,
                    settings[Pref.fade] * 1000L, fadeStart, _clock.subscriptionCount.value > 0)
                if (wait == null) timingChanges.receive()
                else withTimeoutOrNull(wait) { timingChanges.receive() }
            }
        }
    }

    private suspend fun restore() {
        val saved = snapshots.readPlayback(dao::savedPlayback) ?: return
        val options = app.settings.read()
        val (queue, playlist) = withContext(Dispatchers.IO) {
            val library = catalog.snapshot(options, saved.rows)
            val queue = saved.resolveQueue(library.byId, options[Pref.remember]) ?: return@withContext null
            queue to queue.items.map { it.playable() }
        } ?: return
        if (selection != 0) return
        _transport.value = state.copy(listen = saved.state.listen)
        player.shuffleModeEnabled = saved.state.shuffle
        player.repeatMode = saved.state.repeatMode
        player.setMediaItems(playlist, queue.current, queue.position)
        queue.order?.let(player::useOrder)
        refreshQueue()
        restoredRanksChanged = queue.needsNewRanks
        if (!app.onlineEnabled && state.queue.any(Item::online)) {
            reconcileAccess { !it.online }
            restoredRanksChanged = true
        }
        updateVideo()
        publish()
    }

    private fun eject(id: String) {
        // Release the active data source before Android detaches the filesystem. Waiting
        // for a subsequent MediaStore scan can leave this process holding the drive open.
        if (state.current?.media?.onDrive(id) == true) {
            player.pause()
            player.stop()
        }
        reconcileAccess { !it.onDrive(id) }
    }

    private fun reconcileAccess(
        message: String = "Storage access changed. Unavailable files left the queue.",
        allows: (Media) -> Boolean,
    ) {
        val items = state.queue
        if (items.all { allows(it.media) }) return
        operation?.cancel()
        additions?.cancel()
        recovery?.cancel()
        if (state.current?.let { !allows(it.media) } == true) player.pause()
        // Removing contiguous runs from the end keeps the remaining indices and playback position.
        var end = items.size
        while (end > 0) {
            if (allows(items[end - 1].media)) {
                end--
                continue
            }
            var start = end - 1
            while (start > 0 && !allows(items[start - 1].media)) start--
            player.removeMediaItems(start, end)
            end = start
        }
        catalog.report(message)
    }

    private fun updateSound() {
        val headset = settings[Pref.headset].takeIf { it.isNotBlank() && state.route.headphones }
        pipeline.sound = Sound.parse(headset ?: settings[Pref.sound])
    }

    private fun updateSystemSaver() {
        val active = power.isPowerSaveMode
        if (active == state.systemSaver) return
        _transport.value = state.copy(systemSaver = active)
        updateMeter()
        updateCrossfade()
        timingChanges.trySend(Unit)
    }

    private fun applySettings() {
        updateSound()
        updateMeter()
        val params = PlaybackParameters(settings[Pref.speed].coerceIn(50, 250) / 100f,
            settings[Pref.pitch].coerceIn(60, 160) / 100f)
        if (player.playbackParameters != params) player.playbackParameters = params
        val attributes = mediaAttributes(settings[Pref.spatial])
        if (player.audioAttributes != attributes) player.setAudioAttributes(attributes, true)
        spatial.update(player.audioSessionId, settings[Pref.spatial], state.route.headphones)
        updateVideo()
        updateCrossfade()
        timingChanges.trySend(Unit)
    }

    private fun mediaAttributes(allowSpatial: Boolean) = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .setSpatializationBehavior(if (allowSpatial) C.SPATIALIZATION_BEHAVIOR_AUTO
            else C.SPATIALIZATION_BEHAVIOR_NEVER).build()

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
        spatial.update(audioSessionId, settings[Pref.spatial], state.route.headphones)
    }

    private fun updateCrossfade() {
        val seconds = settings[Pref.crossfade]
        val current = state.current
        val next = if (seconds > 0) state.queue.getOrNull(player.nextMediaItemIndex) else null
        val minDuration = (2 * seconds + 1) * 1000L
        pipeline.crossfade.request = if (seconds in 1..4 && current != null && next != null &&
            current.uri != next.uri && !current.video && !next.video && !current.online && !next.online &&
            minOf(current.duration, next.duration) >= minDuration &&
            !state.savingPower(settings) && settings[Pref.speed] == 100 && settings[Pref.pitch] == 100 &&
            settings[Pref.fade] == 0 && state.sleepUntil == null && !state.endOfTrack &&
            state.loopA == null && player.repeatMode != Player.REPEAT_MODE_ONE)
            Overlap(current.uri, next.uri, seconds) else null
    }

    fun visible(value: Boolean) {
        foreground = value
        if (!value) {
            checkpoint()
        } else {
            updateSystemSaver()
            output.refresh()
            spatial.update(player.audioSessionId, settings[Pref.spatial], state.route.headphones, force = true)
        }
        applySettings()
    }

    fun videoSurface(value: Boolean, owner: Any, dispose: Boolean = false) {
        // Animated destinations can overlap. Releasing the old preview must leave the next one active.
        if (value) surfaces.add(owner) else surfaces.remove(owner)
        if (dispose && surfaces.isEmpty()) player.clearVideoSurface()
        updateVideo()
        if (surfaces.isEmpty()) checkOutput() else surfaceWait?.cancel()
    }

    fun meterVisible(owner: Any, visible: Boolean) {
        if (visible) meters.add(owner) else meters.remove(owner)
        updateMeter()
    }

    internal fun waveformVisible(owner: Any, visible: Boolean) {
        if (visible) waveforms.add(owner) else waveforms.remove(owner)
        updateMeter()
    }

    private fun updateMeter() {
        pipeline.waveform.visible = foreground && waveforms.isNotEmpty() && !state.savingPower(settings)
        pipeline.meter = foreground && meters.isNotEmpty() && settings[Pref.visualizer] && !state.savingPower(settings)
    }

    fun listen(value: Boolean) {
        _transport.value = state.copy(listen = value)
        // While a preview is still on screen, leave its last picture intact. Switching to
        // Listen removes that surface, whose disposal disables video in the same UI commit.
        if (!value || !foreground || surfaces.isEmpty()) updateVideo()
        checkpoint()
    }

    private fun updateVideo() {
        val disabled = state.listen || !foreground || surfaces.isEmpty()
        val params = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disabled)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, disabled || !settings[Pref.subtitles])
            .build()
        if (player.trackSelectionParameters != params) player.trackSelectionParameters = params
    }

    private fun requestPlayback(block: suspend CoroutineScope.() -> Unit): Job = scope.launch {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            val message = "Couldn't open this selection. Refresh your library and try again."
            if (state.current == null) _transport.value = state.copy(error = message)
            catalog.report(message)
        } finally {
            automatic.changed()
        }
    }

    private suspend fun prepareItems(items: List<Item>): List<MediaItem> = withContext(Dispatchers.Default) {
        if (items.any(Item::online)) {
            check(app.onlineEnabled)
            catalog.rememberStreams(items)
            check(app.onlineEnabled)
        }
        items.mapIndexed { i, item ->
            if (i % 128 == 0) ensureActive()
            item.playable()
        }
    }

    fun play(items: List<Item>, index: Int, listen: Boolean = settings[Pref.audioOnly],
        shuffle: Boolean = false, start: Long? = null) {
        if (index !in items.indices) return
        selection++
        automatic.withdraw(replacing = true)
        failures = 0
        operation?.cancel()
        additions?.cancel()
        additions = null
        recovery?.cancel()
        operation = requestPlayback {
            val smart = settings[Pref.smart]
            val order = if (shuffle) withContext(Dispatchers.Default) { newOrder(items, smart) } else null
            val at = order?.first() ?: index
            val first = items[at]
            val startAt = start ?: if (settings[Pref.remember] && (first.video || first.duration >= 600_000)) {
                val pending = snapshots.awaitPending()?.positions?.firstOrNull { it.uri == first.uri }
                resumeAt(pending?.position ?: dao.position(first.uri) ?: 0, first.duration)
            } else 0
            val playlist = prepareItems(items)
            initialized = true
            _transport.value = state.copy(listen = listen, error = null, loopA = null, loopB = null)
            player.shuffleModeEnabled = shuffle
            updateVideo()
            player.setMediaItems(playlist, at, startAt)
            if (order != null) player.useOrder(order)
            player.prepare()
            player.play()
        }
    }

    fun enqueue(items: List<Item>, next: Boolean = false) {
        if (items.isEmpty()) return
        if (player.mediaItemCount == 0 && operation?.isActive != true) return play(items, 0)
        automatic.withdraw()
        val generation = selection
        val previous = additions ?: operation
        additions = requestPlayback {
            previous?.join()
            if (generation != selection) return@requestPlayback
            val playlist = prepareItems(items)
            if (generation != selection || player.mediaItemCount == 0) return@requestPlayback
            val current = player.currentMediaItemIndex
            val at = if (next) current + 1 else player.mediaItemCount
            val order = player.playOrder()
            player.addMediaItems(at, playlist)
            if (order.isNotEmpty()) player.useOrder(insertInOrder(order, current, at, playlist.size, next))
            catalog.report(if (next) "Playing next" else "Added to queue")
        }
    }

    fun toggle() {
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            player.pause()
        } else if (player.mediaItemCount > 0) {
            failures = 0
            _transport.value = state.copy(error = null)
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition(state.order.firstOrNull() ?: 0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    fun jump(index: Int) {
        if (index !in 0 until player.mediaItemCount) return
        recovery?.cancel()
        failures = 0
        player.seekToDefaultPosition(index)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }

    fun previous() {
        if (player.currentPosition > 3000 || !player.hasPreviousMediaItem()) seek(0) else player.seekToPreviousMediaItem()
    }
    internal fun previousTrack() {
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else seek(0)
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem() else if (player.mediaItemCount > 0) player.seekToDefaultPosition(state.order.firstOrNull() ?: 0)
    }
    fun seek(ms: Long) {
        val duration = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        player.seekTo(ms.coerceIn(0, duration))
        updateClock()
    }
    fun skip(sign: Int) = seek(player.currentPosition + sign * settings[Pref.skip] * 1000L)
    fun repeat() { player.repeatMode = when (player.repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
    } }
    fun shuffle() {
        automatic.withdraw()
        if (!player.shuffleModeEnabled && state.queue.isNotEmpty()) {
            player.useOrder(newOrder(state.queue, settings[Pref.smart], player.currentMediaItemIndex))
        }
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun move(from: Int, to: Int) {
        val order = state.order
        if (from !in state.queue.indices || to !in state.queue.indices || from == to) return
        automatic.moving(state.queue[order.getOrNull(from) ?: from], to == state.queue.lastIndex)
        if (order.isEmpty()) player.moveMediaItem(from, to)
        else player.useOrder(order.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Switch only the playing slot, even if the same URI occurs more than once in a shuffle. */
    internal fun switchVersion(index: Int, expected: String, replacement: Item): Boolean {
        if (operation?.isActive == true || additions?.isActive == true || player.currentMediaItemIndex != index ||
            player.currentMediaItem?.mediaId != expected) return false
        val current = state.current ?: return false
        if (current.uri != expected || replacement.uri == expected || current.online != replacement.online) return false
        if (replacement.online) {
            if (!app.onlineEnabled || replacement.needsDetails) return false
            catalog.rememberStreams(listOf(replacement))
        } else if (!replacement.uri.startsWith("content://") || !replacement.media.available) return false
        automatic.withdraw()
        val start = if (current.sameTiming(replacement)) resumeAt(player.currentPosition, replacement.duration) else 0L
        val order = player.playOrder()
        val resume = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        recovery?.cancel()
        failures = 0
        if (!resume) player.pause()
        player.replaceMediaItem(index, replacement.playable())
        if (order.isNotEmpty()) player.useOrder(order)
        player.seekTo(index, start)
        if (resume && player.playbackState == Player.STATE_IDLE) player.prepare()
        player.playWhenReady = resume
        refreshQueue()
        publish()
        updateVideo()
        checkpoint(queueChanged = true)
        return true
    }

    fun loop() {
        val position = player.currentPosition
        val a = state.loopA
        _transport.value = when {
            a == null -> state.copy(loopA = position)
            state.loopB != null -> state.copy(loopA = null, loopB = null)
            position > a + 500 -> state.copy(loopB = position)
            else -> { catalog.report("Choose an end point after A"); state }
        }
        updateCrossfade()
        automatic.changed()
        timingChanges.trySend(Unit)
    }

    fun sleep(minutes: Int?, end: Boolean = false, fade: Boolean = true) {
        val deadline = minutes?.let { SystemClock.elapsedRealtime() + it * 60_000L }
        _transport.value = state.copy(sleepUntil = deadline, endOfTrack = end, fadeSleep = fade)
        player.pauseAtEndOfMediaItems = end
        automatic.changed()
        updateCrossfade()
        if (!end && minutes == null) player.volume = 1f
        timingChanges.trySend(Unit)
    }

    fun selectTrack(type: Int, group: Tracks.Group?, index: Int = 0) {
        val selection = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(type, false).clearOverridesOfType(type)
        if (group != null) selection.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
        player.trackSelectionParameters = selection.build()
    }

    fun subtitles(config: MediaItem.SubtitleConfiguration) {
        val item = state.current ?: return
        player.replaceMediaItem(player.currentMediaItemIndex, item.playable(listOf(config)))
    }

    private fun refreshQueue() {
        val items = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).localConfiguration?.tag as? Item }
        _transport.value = state.copy(queue = items, index = player.currentMediaItemIndex, order = player.playOrder())
    }

    private fun publish() {
        _transport.value = state.copy(index = player.currentMediaItemIndex, playing = player.isPlaying,
            loading = player.playbackState == Player.STATE_BUFFERING && player.playWhenReady,
            waitingForFocus = player.playWhenReady && player.playbackSuppressionReason ==
                Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
            shuffle = player.shuffleModeEnabled, repeat = player.repeatMode)
        updateClock()
    }

    private fun updateClock() {
        _clock.value = Clock(player.currentPosition.coerceAtLeast(0),
            player.duration.takeIf { it > 0 } ?: state.current?.duration ?: 0L)
    }

    private fun checkpoint(queueChanged: Boolean = false) {
        // An empty restore after losing access is not a request to erase the saved playhead.
        if (!initialized || (!queueChanged && state.queue.isEmpty())) return
        val remember = settings[Pref.remember]
        val position = if (!remember || player.playbackState == Player.STATE_ENDED) 0 else player.currentPosition.coerceAtLeast(0)
        val staged = automatic.hasStagedTail()
        val items = if (queueChanged || restoredRanksChanged) {
            if (staged) state.queue.dropLast(1) else state.queue
        } else null
        val order = if (staged && items != null) state.order.filter { it < items.size } else state.order
        restoredRanksChanged = false
        val saved = Playback(current = player.currentMediaItemIndex, position = position,
            shuffle = player.shuffleModeEnabled, repeatMode = player.repeatMode, listen = state.listen)
        val resume = if (remember) player.currentMediaItem?.let { Resume(it.mediaId, position) } else null
        snapshots.save(items, saved, resume, order)
        lastSave = SystemClock.elapsedRealtime()
    }

    fun resetHistoryClock() {
        listening.reset(if (player.isPlaying) SystemClock.elapsedRealtime() else 0L)
    }

    private fun record(force: Boolean, uri: String? = player.currentMediaItem?.mediaId) {
        if (uri == null || !settings[Pref.history]) return
        val update = listening.take(force) ?: return
        catalog.record(uri, update.addPlay, update.seconds, settings[Pref.dailyReplay])
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        val deadline = state.sleepUntil
        if (deadline != null && now >= deadline) {
            player.pause()
            sleep(null)
        }
        if (!player.isPlaying) return
        listening.advance(now, settings[Pref.history])
        record(force = false)
        if (now - lastSave >= 10_000) checkpoint()
        // Timed lyrics may have a home screen subscriber after the activity stops.
        if (foreground || state.loopB != null || _clock.subscriptionCount.value > 0) updateClock()
        state.loopB?.let { if (player.currentPosition >= it) seek(state.loopA ?: 0L) }
        val fade = settings[Pref.fade] * 1000L
        val remaining = if (player.duration > 0) player.duration - player.currentPosition else Long.MAX_VALUE
        val target = state.fadeVolume(now, fadeStart, fade, remaining)
        if (player.volume != target) player.volume = target
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        // Extractor metadata can change without a playlist mutation. Avoid walking the whole queue.
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) queueChanged = true
    }

    override fun onEvents(player: Player, events: Player.Events) {
        val changed = queueChanged || events.contains(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)
        queueChanged = false
        if (changed) refreshQueue()
        if (events.containsAny(Player.EVENT_TRACKS_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED)) checkOutput()
        publish()
        updateCrossfade()
        automatic.changed()
        if (changed || events.containsAny(Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY,
                Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_PLAYBACK_PARAMETERS_CHANGED))
            timingChanges.trySend(Unit)
        if (changed || events.containsAny(Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY,
                Player.EVENT_REPEAT_MODE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION)) checkpoint(changed)
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        val previous = oldPosition.mediaItem?.mediaId ?: return
        if (settings[Pref.remember] && previous != newPosition.mediaItem?.mediaId) {
            val pos = if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) 0 else oldPosition.positionMs
            snapshots.save(position = Resume(previous, pos.coerceAtLeast(0)))
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // Network wake mode is useful only for a live online source. Local queues do not
        // need a Wi-Fi lock, and Media3 releases both locks when playback stops.
        val streaming = mediaItem?.mediaId?.let(::isStreamUri) == true && app.onlineEnabled
        if (streaming != networkWake) {
            player.setWakeMode(if (streaming) C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL)
            networkWake = streaming
        }
        if (automatic.consumed(mediaItem)) queueChanged = true
        decoders.nextItem()
        surfaceWait?.cancel()
        // Media3 already points at the next item. Credit the outgoing queue occurrence.
        val now = SystemClock.elapsedRealtime()
        listening.advance(now, settings[Pref.history])
        record(force = true, uri = state.current?.uri)
        listening.reset(if (player.isPlaying) now else 0L)
        pipeline.replayGain = null
        _transport.value = state.copy(loopA = null, loopB = null, error = null)
        fadeStart = SystemClock.elapsedRealtime()
        if (settings[Pref.fade] > 0) player.volume = 0f
        updateVideo()
    }

    override fun onTracksChanged(tracks: Tracks) {
        _tags.value = readTags(tracks)
        pipeline.replayGain = tags.value.gain
        _transport.value = state.copy(trackRevision = state.trackRevision + 1)
    }

    private fun checkOutput(waitForSurface: Boolean = true) {
        // Media3 may advance the clock on a recognized container with no usable decoder.
        // Wait until track selection is complete. A disabled video track can still be supported.
        if (!player.playWhenReady || player.playbackState != Player.STATE_READY) return
        val tracks = player.currentTracks
        if (tracks.isEmpty || tracks.isTypeSelected(C.TRACK_TYPE_AUDIO) || tracks.isTypeSupported(C.TRACK_TYPE_AUDIO)) return
        if (tracks.isTypeSelected(C.TRACK_TYPE_VIDEO) || tracks.isTypeSupported(C.TRACK_TYPE_VIDEO)) {
            when {
                state.listen || !foreground || (surfaces.isEmpty() && !waitForSurface) -> {
                    player.pause()
                    catalog.report(if (state.listen) "No playable audio. Choose Watch to view the video."
                        else "No playable audio. Open the video to continue.")
                }
                surfaces.isEmpty() && surfaceWait?.isActive != true -> {
                    // The incoming preview or fullscreen surface may still be waiting for its size.
                    // Recheck the current tracks before pausing a video that has no soundtrack.
                    surfaceWait = scope.launch {
                        delay(600)
                        checkOutput(waitForSurface = false)
                    }
                }
            }
            return
        }
        player.stop()
        reportFailure("This device can’t decode this recording.", null)
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            if (player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO) ||
                player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) failures = 0
            fadeStart = SystemClock.elapsedRealtime()
            listening.resume(fadeStart)
            if (settings[Pref.fade] > 0) player.volume = 0f
        } else {
            listening.pause(SystemClock.elapsedRealtime(), settings[Pref.history])
            record(force = true)
        }
    }

    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        if (settings[Pref.pauseOnLoss] &&
            playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) player.pause()
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (!playWhenReady) {
            recovery?.cancel()
            surfaceWait?.cancel()
        }
        if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
            state.endOfTrack) sleep(null)
    }

    override fun onPlayerError(error: PlaybackException) {
        if (state.current?.online == true) {
            val issue = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<com.suna.player.online.UnavailableMusic>().firstOrNull()?.issue
            // Skip a single unavailable recording only. Stop on network, service or sign-in errors.
            if (issue != com.suna.player.online.MusicIssue.Recording) player.pause()
            reportFailure(issue?.explanation
                ?: "Couldn't stream this track. Check your connection and tap play to retry.", error)
            return
        }
        if (player.playerError === error && player.playbackState == Player.STATE_IDLE &&
            player.currentMediaItem != null && decoders.retry(error)) {
            // Preparing the same item retains position, queue and playWhenReady.
            player.prepare()
            return
        }
        val message = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "Can't access this file. Check the folder or media permission."
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> "This device can’t decode this recording."
            else -> "This file is damaged or its format isn't supported."
        }
        reportFailure(message, error)
    }

    private fun reportFailure(message: String, error: PlaybackException?) {
        _transport.value = state.copy(error = message)
        catalog.report(message)
        failures++
        recovery?.cancel()
        if (player.playWhenReady && failures < min(4, player.mediaItemCount) && player.hasNextMediaItem()) {
            val captured = selection
            recovery = scope.launch {
                delay(450)
                if (captured == selection && player.playWhenReady && player.playerError === error &&
                    player.playbackState == Player.STATE_IDLE && state.error == message && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                }
            }
        } else player.pause()
    }

    fun close() {
        listening.pause(SystemClock.elapsedRealtime(), settings[Pref.history])
        record(force = true)
        checkpoint()
        drives.close()
        app.unregisterReceiver(powerChanges)
        audio.unregisterAudioDeviceCallback(devices)
        spatial.close()
        scope.cancel()
        player.removeListener(this)
        player.release()
    }
}
