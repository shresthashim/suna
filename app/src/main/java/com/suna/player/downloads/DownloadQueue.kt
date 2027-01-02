package com.suna.player.downloads

import android.content.Intent
import android.net.*
import android.os.Build
import android.os.SystemClock
import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.online.*
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

internal enum class TransferState { Queued, Checking, Saving, Paused, Waiting, Failed, Complete }

internal data class Transfer(
    val id: Long,
    val song: PendingSong,
    val inMusic: Boolean,
    val state: TransferState = TransferState.Queued,
    val original: Original? = null,
    val reading: DownloadReading = DownloadReading(),
    val message: String? = null,
    val saved: SavedOriginal? = null,
    val alternative: Original? = null,
) {
    val active get() = state == TransferState.Checking || state == TransferState.Saving
    val finished get() = state == TransferState.Complete || state == TransferState.Failed
}

/** UI, service and notification actions all mutate the queue on the main dispatcher. */
internal class DownloadQueue(private val app: Suna) {
    private val updates = MutableStateFlow<List<Transfer>>(emptyList())
    val entries = updates.asStateFlow()
    private var nextId = SystemClock.elapsedRealtime()
    private class Running(val id: Long, val job: Job, val claimed: AtomicBoolean)
    private var running: Running? = null
    private var connecting = false
    private var rescan = false
    private val changes = Channel<Unit>(Channel.CONFLATED)
    private val work = mutableMapOf<Long, Work>()

    // Document grants are single-use. This object is dropped on completion, cancellation or failure.
    private class Work(val uri: Uri?, val inspect: suspend (String) -> Original, val save: OriginalTransfer)

    init {
        val generation = app.onlineSession
        app.scope.launch {
            val journal = withContext(Dispatchers.IO) { DownloadJournal(app) }
            val stored = withContext(Dispatchers.IO) { journal.read() }
            val enabled = app.settings.values.filterNotNull().first()[Pref.online]
            // A previous process can be restored only if the user has never opted out
            // since this launch. A slow disk read must not erase newly queued songs.
            if (enabled && generation == 0L && app.onlineSession == generation && Build.VERSION.SDK_INT >= 29) {
                val fresh = updates.value
                val restored = stored.filter { song -> fresh.none { it.song.item.uri == song.item.uri } }
                    .take((QUEUE_LIMIT - fresh.count { !it.finished }).coerceAtLeast(0))
                    .map { Transfer(++nextId, it, true, TransferState.Paused, message = "Interrupted · restart to save") }
                updates.value = fresh + restored
            }
            // Compact a stale or interrupted journal using the current state, including new work.
            if (stored.isNotEmpty() || !enabled || app.onlineSession != generation) changes.trySend(Unit)
            for (change in changes) {
                val pending = updates.value.filter { it.inMusic && !it.finished }.map { it.song }
                try {
                    withContext(Dispatchers.IO) { journal.write(pending) }
                } catch (_: IOException) {
                    app.catalog.report("Couldn’t remember pending downloads")
                }
            }
        }
        app.scope.launch {
            app.settings.values.filterNotNull().map { it[Pref.online] to it[Pref.wifiDownloads] }
                .distinctUntilChanged().collect { (enabled, _) ->
                    if (!enabled) clear() else checkConnection()
                }
        }
    }

    private val wifiOnly get() = app.settings.values.value?.get(Pref.wifiDownloads) == true
    private val connectivity by lazy { checkNotNull(app.getSystemService(ConnectivityManager::class.java)) }
    private val networks = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = changed()
        override fun onLost(network: Network) = changed()
        private fun changed() { app.scope.launch { checkConnection() } }
    }
    private var observing = false
    private var managerVisible = false

    fun visible(visible: Boolean) {
        managerVisible = visible
        checkConnection()
    }

    private fun allowed() = !wifiOnly || runCatching {
        connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }.getOrDefault(false)

    private fun observeNetwork() {
        val watch = wifiOnly && updates.value.any { it.active || it.state == TransferState.Queued ||
            (managerVisible && it.state == TransferState.Waiting) }
        if (watch == observing) return
        observing = if (watch) runCatching { connectivity.registerDefaultNetworkCallback(networks) }.isSuccess
            else {
                runCatching { connectivity.unregisterNetworkCallback(networks) }
                false
            }
    }

    private fun checkConnection() {
        if (updates.value.isEmpty()) return
        if (!allowed()) {
            for (entry in updates.value) {
                if (entry.active || entry.state == TransferState.Queued) waitForWifi(entry)
            }
        } else if (managerVisible && updates.value.any { it.state == TransferState.Waiting }) {
            updates.value = updates.value.map {
                if (it.state == TransferState.Waiting) it.copy(state = TransferState.Queued, message = null) else it
            }
            wake()
        }
        observeNetwork()
    }

    private fun waitForWifi(entry: Transfer) {
        if (!interrupt(entry.id)) return
        if (entry.inMusic) update(entry.copy(state = TransferState.Waiting, reading = DownloadReading(),
            message = "Waiting for Wi-Fi · open Downloads on Wi-Fi to restart"))
        else {
            work.remove(entry.id)
            update(entry.copy(state = TransferState.Failed, message = "Wi-Fi required. Choose the folder again on Wi-Fi."))
        }
    }

    private fun update(value: Transfer, persist: Boolean = true) {
        val list = updates.value
        val index = list.indexOfFirst { it.id == value.id }
        if (index < 0) return
        updates.value = list.toMutableList().also { it[index] = value }
        if (persist) changes.trySend(Unit)
    }

    private fun append(song: PendingSong, file: Original? = null, task: Work? = null): Long? {
        if (!app.onlineEnabled || task?.uri == null && Build.VERSION.SDK_INT < 29) return null
        val list = updates.value
        if (list.any { !it.finished && it.song.item.uri == song.item.uri }) return null
        if (list.count { !it.finished } >= QUEUE_LIMIT) return null
        val id = ++nextId
        if (task != null) work[id] = task
        val receipts = list.filter { it.finished && it.song.item.uri != song.item.uri }.takeLast(29)
        list.filter { it.finished && it !in receipts }.forEach { work.remove(it.id) }
        updates.value = receipts + list.filterNot { it.finished } + Transfer(id, song, task?.uri == null, original = file)
        changes.trySend(Unit)
        return id
    }

    fun enqueue(file: Original, uri: Uri?, inspect: suspend (String) -> Original, save: OriginalTransfer): Long? {
        if (!file.track.item.online || !file.track.downloadable || uri != null && uri.scheme != "content") return null
        val id = append(PendingSong(file.track.item, file.type, file.parallel), file, Work(uri, inspect, save))
        if (id != null) wake()
        return id
    }

    fun enqueueBatch(
        songs: List<StreamResult>, provider: Provider,
        inspect: suspend (String) -> Original = app.music::inspectAudio, save: OriginalTransfer = app.music.saveAudio,
    ): Int {
        val fast = app.settings.values.value?.get(Pref.fastDownload) == true
        val count = songs.filter { it.canDownloadIn(provider) }.distinctBy { it.item.uri }
            .take(QUEUE_LIMIT).count { append(PendingSong(it.item, null, fast), task = Work(null, inspect, save)) != null }
        if (count > 0) wake()
        return count
    }

    private fun wake() {
        checkConnectionBeforeStart()
        if (connecting || running != null || updates.value.none { it.state == TransferState.Queued }) return
        connecting = true
        try {
            app.startForegroundService(Intent(app, DownloadService::class.java))
        } catch (_: RuntimeException) {
            stop("Android couldn’t start the download. Open Suna to retry.")
        }
    }

    private fun checkConnectionBeforeStart() {
        if (!allowed()) updates.value.filter { it.state == TransferState.Queued }.forEach(::waitForWifi)
        observeNetwork()
    }

    // Cancellation and the storage writer race for the same claim. Once the file is going
    // public it must finish with a receipt, even if Pause was tapped in the last millisecond.
    private fun interrupt(id: Long): Boolean {
        val active = running?.takeIf { it.id == id && it.job.isActive } ?: return true
        if (!active.claimed.compareAndSet(false, true)) return false
        active.job.cancel()
        return true
    }

    fun cancel(id: Long) {
        if (!interrupt(id)) return
        updates.value = updates.value.filterNot { it.id == id }
        work.remove(id)
        changes.trySend(Unit)
        observeNetwork()
    }

    fun clearFinished() {
        updates.value.filter { it.finished }.forEach { work.remove(it.id) }
        updates.value = updates.value.filterNot { it.finished }
    }

    fun clear() {
        updates.value = emptyList()
        work.clear()
        running?.let { interrupt(it.id) }
        changes.trySend(Unit)
        observeNetwork()
    }

    fun pause(id: Long) {
        val item = updates.value.find { it.id == id && it.inMusic && !it.finished } ?: return
        if (!interrupt(id)) return
        update(item.copy(state = TransferState.Paused, reading = DownloadReading(), message = "Paused · restart from the beginning"))
        observeNetwork()
    }

    fun restart(id: Long) {
        val item = updates.value.find { it.id == id && it.inMusic && !it.active } ?: return
        if (!app.onlineEnabled || item.state == TransferState.Complete || item.alternative != null) return
        if (item.finished && updates.value.count { !it.finished } >= QUEUE_LIMIT) {
            app.catalog.report("Download queue full. Finish or cancel another song first.")
            return
        }
        update(item.copy(state = TransferState.Queued, message = null, reading = DownloadReading()))
        wake()
    }

    fun stop(reason: String) {
        connecting = false
        for (item in updates.value.filter { it.active || it.state == TransferState.Queued }) {
            if (!interrupt(item.id)) continue
            if (!item.inMusic) work.remove(item.id)
            update(item.copy(state = if (item.inMusic) TransferState.Paused else TransferState.Failed, message = reason))
        }
        observeNetwork()
    }

    /** A single foreground service owns one transfer. Fast Download can still split that file in two. */
    suspend fun drain() = coroutineScope {
        connecting = false
        try {
            while (app.onlineEnabled) {
                ensureActive()
                checkConnectionBeforeStart()
                val entry = updates.value.firstOrNull { it.state == TransferState.Queued } ?: break
                val claimed = AtomicBoolean()
                val job = launch(start = CoroutineStart.LAZY) { execute(entry, claimed) }
                running = Running(entry.id, job, claimed)
                job.join()
                running = null
            }
        } finally {
            running = null
            observeNetwork()
            // Coalesce a burst of completed Music files instead of rescanning all sources per song.
            if (rescan) {
                rescan = false
                app.catalog.scan(change = true)
            }
        }
    }

    private suspend fun execute(entry: Transfer, claimed: AtomicBoolean) {
        val task = work[entry.id] ?: Work(null, app.music::inspectAudio, app.music.saveAudio)
        var file = entry.original
        val item = entry.song.item
        try {
            update(entry.copy(state = TransferState.Checking))
            if (file == null) {
                val offered = withTimeoutOrNull(40_000) { task.inspect(item.uri) } ?: throw IOException()
                if (offered.track.item.uri != item.uri || !offered.track.downloadable) throw DownloadUnavailable()
                val format = entry.song.format
                val chosen = if (format == null || format == offered.type) offered else
                    offered.choose(offered.choices.firstOrNull { it.type == format } ?: throw AudioFileChanged())
                file = chosen.copy(parallel = entry.song.fast && chosen.canUseRanges)
            }
            currentCoroutineContext().ensureActive()
            val active = entry.copy(state = TransferState.Saving, original = file,
                song = entry.song.copy(item = file.track.item, format = file.type, fast = file.parallel))
            update(active)
            val receipt = transfer(active, file, task, claimed)
            update(active.copy(state = TransferState.Complete, saved = receipt))
            work.remove(entry.id)
            rescan = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val message = downloadMessage(item.provider, e, file?.type)
            update(entry.copy(state = TransferState.Failed, message = message, original = file,
                alternative = file?.alternativeAfter(e)))
            if (!entry.inMusic) work.remove(entry.id)
        }
    }

    private suspend fun transfer(
        entry: Transfer, file: Original, task: Work, claimed: AtomicBoolean,
    ): SavedOriginal = coroutineScope {
        val meter = DownloadMeter(file.bytes)
        val progress = Channel<DownloadReading>(Channel.CONFLATED)
        val reader = launch {
            for (reading in progress) {
                update(entry.copy(reading = reading), persist = false)
                delay(150)
            }
        }
        try {
            app.saveToDevice(file, task.uri, { app.onlineEnabled }, task.save, { claimed.compareAndSet(false, true) }) {
                progress.trySend(meter.read(it, SystemClock.elapsedRealtime()))
            }
        } finally {
            progress.close()
            reader.cancel()
        }
    }
}
