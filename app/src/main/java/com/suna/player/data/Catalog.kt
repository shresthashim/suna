package com.suna.player.data

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import androidx.core.net.toUri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.room.withTransaction
import com.suna.player.domain.isHidden
import com.suna.player.online.ProviderLyrics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.util.UUID

internal fun Library.withDetails(details: Map<String, StreamResult>): Library {
    if (streams.isEmpty() || details.isEmpty()) return this
    val hydrated = streams.map { item ->
        val media = details[item.uri]?.item?.media
        if (media == null || media == item.media) item else Item(media, item.mark)
    }
    if (hydrated == streams) return this
    return copy(streams = hydrated, byId = byId + hydrated.associateBy(Item::uri))
}

private const val EXTERNAL_TREE = "content://com.android.externalstorage.documents/tree/"

internal fun volume(source: String) = when {
    source.startsWith("store:") -> when (val name = source.substringAfter(':').substringBefore(':')) {
        "external", "external_primary" -> "primary"
        else -> name.lowercase()
    }
    source.startsWith(EXTERNAL_TREE) -> source.removePrefix(EXTERNAL_TREE)
        .lowercase().replace("%3a", ":").substringBefore(':')
    else -> null
}

private data class Location(val volume: String, val folder: String, val name: String, val bytes: Long)

/** A filename and size are only a hint. Merge when the provider identifies the same path and drive. */
private fun overlaps(candidates: Set<Item>, personal: Map<String, Mark>, hiddenAliases: MutableSet<String>): Set<String> {
    if (candidates.none { it.media.source.startsWith(EXTERNAL_TREE) }) return emptySet()
    val places = candidates.groupBy { item ->
        val file = item.media
        val legacy = file.legacyDrive()
        if (legacy != null) {
            val folder = file.folder.removePrefix("/storage/").substringAfter('/', "")
            Location(legacy, folder, file.file, file.size)
        } else volume(file.source)?.let { Location(it, file.folder, file.file, file.size) }
    }
    val skip = mutableSetOf<String>()
    for ((path, group) in places) {
        if (path == null || group.size < 2 || group.count { it.media.source.startsWith("store:") } > 1) continue
        // Hiding a recording applies to all its known access paths. Keep the original mark
        // as the single place to undo the action in Settings.
        if (group.any { it.mark.hidden }) {
            group.mapTo(hiddenAliases) { it.uri }
            continue
        }
        val chosen = group.maxWith(compareBy<Item> { it.uri in personal }.thenBy { it.media.source.startsWith("store:") })
        for (item in group) if (item !== chosen) skip += item.uri
    }
    return skip
}

internal fun buildLibrary(
    files: List<Media>, marks: List<Mark>, filter: Filters, previous: Map<String, Item> = emptyMap(),
): Library {
    val personal = marks.associateBy(Mark::uri)
    val visible = ArrayList<Item>(files.size)
    val hidden = mutableListOf<Item>()
    val streams = mutableListOf<Item>()
    val candidates = linkedSetOf<Item>()
    val seen = hashMapOf<Pair<String, Long>, Item>()
    for (file in files) {
        // A play count or favorite change should not invalidate the search text of every recording.
        val existing = previous[file.uri]
        val mark = personal[file.uri] ?: Mark(file.uri)
        val item = if (existing != null && existing.media == file && existing.mark == mark)
            existing else Item(file, mark)
        // Online references can resolve in a chosen playlist or saved queue. Never add them
        // to local search, folders, device-wide shuffle or automatic home recommendations.
        if (file.source == AUDIUS || file.source == YOUTUBE) {
            if (filter.online && file.online && !mark.hidden) streams.add(item)
            continue
        }
        if (item.mark.hidden) hidden.add(item)
        if (!filter.hidden && isHidden(file.folder, file.file)) continue
        if (file.duration in 1L until filter.duration * 1000L) continue
        if (filter.excluded.any { file.folder == it || file.folder.startsWith("$it/") }) continue
        if (file.size > 0) {
            val other = seen.putIfAbsent(file.file.lowercase() to file.size, item)
            if (other != null) {
                candidates.add(other)
                candidates.add(item)
            }
        }
        visible.add(item)
    }
    // Playlists, edits and saved queues keep resolving the exact URI used before a folder overlapped.
    val hiddenAliases = mutableSetOf<String>()
    val skip = if (filter.merge) overlaps(candidates, personal, hiddenAliases) else emptySet()
    val accessible = if (hidden.isEmpty()) visible else visible.filterNot { it.mark.hidden || it.uri in hiddenAliases }
    val shown = if (skip.isEmpty()) accessible else accessible.filterNot { it.uri in skip }
    val matches = if (hidden.isEmpty()) candidates.toList() else {
        candidates.filterNot { it.mark.hidden || it.uri in hiddenAliases }
            .groupBy { it.media.file.lowercase() to it.media.size }
            .values.filter { it.size > 1 }.flatten()
    }
    val byId = accessible.associateByTo(linkedMapOf(), Item::uri)
    streams.associateByTo(byId, Item::uri)
    return Library(shown, matches, hidden, byId, ready = true, streams = streams, history = filter.history)
}

class Catalog(
    internal val context: Context,
    val db: SunaDatabase,
    val settings: Settings,
    private val scope: CoroutineScope,
) {
    val dao = db.library()
    val indexer = Indexer(context, dao)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()
    private val _onlineLyrics = MutableStateFlow<ProviderLyrics?>(null)
    internal val onlineLyrics = _onlineLyrics.asStateFlow()

    internal fun setOnlineLyrics(lyrics: ProviderLyrics?) {
        // A response can complete after the listener has disabled online music.
        _onlineLyrics.value = lyrics?.takeIf { settings.values.value?.get(Pref.online) == true }
    }

    private val details = MutableStateFlow<Map<String, StreamResult>>(emptyMap())
    internal fun detailsFor(uri: String) = details.value[uri]
    internal fun rememberDetails(results: List<StreamResult>, replace: Boolean = true) {
        if (results.isEmpty()) return
        details.update { old ->
            if (settings.values.value?.get(Pref.online) != true) return@update emptyMap()
            val merged = LinkedHashMap(old)
            for (result in results) {
                val uri = result.item.uri
                if (!result.item.online || result.item.needsDetails || (!replace && uri in merged)) continue
                merged.remove(uri)
                merged[uri] = result
            }
            val keys = merged.keys.iterator()
            while (merged.size > 768) {
                keys.next()
                keys.remove()
            }
            merged
        }
    }

    private val onlineEnabled = settings.values.filterNotNull().map { it[Pref.online] }.distinctUntilChanged()
    private val streamIds = dao.streamIds().distinctUntilChanged()

    init {
        scope.launch {
            onlineEnabled.collect {
                if (!it) {
                    details.value = emptyMap()
                    setOnlineLyrics(null)
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            // Browsing another page rarely changes the small subset eligible for disk. Avoid
            // a Room transaction (and a read of every stored title) for each search response.
            combine(onlineEnabled, streamIds, details) { enabled, ids, results ->
                val references = if (enabled) ids.filter { youtubeId(it) != null } else emptyList()
                val labels = references.mapNotNull { uri ->
                    results[uri]?.takeIf { it.cover != null }?.let { uri to it }
                }.toMap()
                Triple(enabled, references, labels)
            }.distinctUntilChanged().collect { (enabled, ids, labels) ->
                try {
                    db.withTransaction { dao.syncStreamTitles(enabled, ids, labels, System.currentTimeMillis()) }
                } catch (_: android.database.sqlite.SQLiteException) {
                    report("Couldn’t update saved song titles")
                }
            }
        }
    }
    private val filters = settings.values.filterNotNull().map(::Filters).distinctUntilChanged()
    private val references = combine(streamIds, dao.streamTitles()) { ids, titles ->
        savedStreams(ids, titles, System.currentTimeMillis())
    }
    private val readable = combine(dao.library(), indexer.grants.filterNotNull()) { rows, grants ->
        rows.filter(grants::allows)
    }.combine(references) { files, streams -> if (streams.isEmpty()) files else files + streams }
    val library = combine(readable, dao.marks(), filters, ::Triple)
        .runningFold(Library()) { old, (files, marks, filter) -> buildLibrary(files, marks, filter, old.byId) }
        .drop(1)
        .combine(details, Library::withDetails)
        .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.WhileSubscribed(5000), Library())
    internal suspend fun snapshot(
        settingsSnapshot: Options? = null,
        restoring: List<QueueRow> = emptyList(),
    ): Library = withContext(Dispatchers.IO) {
        val options = settingsSnapshot ?: settings.read()
        val allowed = currentGrants(options)
        val local = dao.library().first().filter(allowed::allows)
        val rows = if (options[Pref.online]) {
            local + references.first().includingQueueStreams(restoring)
        } else local
        buildLibrary(rows, dao.marks().first(), Filters(options)).withDetails(details.value)
    }

    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            settings.values.value?.get(Pref.folders)?.forEach { key ->
                if (uri == null || uri.authority == key.toUri().authority ||
                    (uri.authority == MediaStore.AUTHORITY && key.startsWith(EXTERNAL_TREE))) {
                    indexer.treeChanged(key)
                }
            }
            changes.tryEmit(Unit)
        }
    }
    private var observation: Job? = null
    private var scheduled: Job? = null
    private var recheckDrive = false

    fun report(text: String) { _messages.tryEmit(text) }

    fun task(failure: String = "Couldn't save that change", block: suspend () -> Unit): Job =
        scope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.w("Suna", "Local operation failed (" + error.javaClass.simpleName + ")")
                report(failure)
            }
        }

    fun scan(force: Boolean = false, change: Boolean = false) {
        if (scheduled?.isActive == true && !force && !change) return
        scheduled = task("Couldn't read the library") { indexer.scan(settings.read(), force, change) }
    }

    internal fun driveChanged() {
        // Mount can precede the scanner's final notification. While the screen is
        // off there is no content observer to see that notification.
        recheckDrive = true
        scan(change = true)
    }

    fun setVisible(visible: Boolean) {
        observation?.cancel()
        if (!visible) return
        trimReplay()
        if (recheckDrive) {
            recheckDrive = false
            scan(change = true)
        }
        observation = scope.launch {
            settings.values.filterNotNull().map { it[Pref.observe] to it[Pref.folders] }
                .distinctUntilChanged().collectLatest { (observe, trees) ->
                    if (!observe) return@collectLatest
                    val resolver = context.contentResolver
                    try {
                        val roots = listOf(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI) + trees.map(Uri::parse)
                        roots.forEach {
                            try {
                                resolver.registerContentObserver(it, true, observer)
                            } catch (_: SecurityException) {
                                report("Some folders need access again")
                            }
                        }
                        changes.collectLatest {
                            delay(750)
                            scan(change = true)
                        }
                    } finally {
                        resolver.unregisterContentObserver(observer)
                    }
                }
        }
    }

    suspend fun update(uri: String, edit: (Mark) -> Mark) = db.withTransaction {
        dao.save(edit(dao.mark(uri) ?: Mark(uri)))
    }

    // A queued write can reach Room after the listener clears history.
    private val historyRevision = java.util.concurrent.atomic.AtomicLong()

    private var lastTrimmed: LocalDate? = null
    private fun trimReplay(today: LocalDate = LocalDate.now()) {
        if (lastTrimmed == today) return
        lastTrimmed = today
        task { dao.trimDayTracks(replayCutoff(today).toString()) }
    }

    fun record(uri: String, played: Boolean, seconds: Long, dailyReplay: Boolean = false) {
        val revision = historyRevision.get()
        val today = LocalDate.now()
        trimReplay(today)
        val day = today.toString()
        val at = System.currentTimeMillis()
        task {
            db.withTransaction {
                if (revision != historyRevision.get() || settings.values.value?.get(Pref.history) != true) {
                    return@withTransaction
                }
                if (played) {
                    val mark = dao.mark(uri) ?: Mark(uri)
                    dao.save(mark.copy(plays = mark.plays + 1, lastPlayed = at))
                }
                if (seconds > 0) {
                    dao.save(Daily(day, (dao.seconds(day) ?: 0) + seconds))
                    if (dailyReplay && settings.values.value?.get(Pref.dailyReplay) == true) {
                        dao.save(DayTrack(day, uri, (dao.daySeconds(day, uri) ?: 0) + seconds))
                    }
                }
            }
        }
    }

    suspend fun create(name: String, items: List<String>): Mix {
        val mix = Mix(UUID.randomUUID().toString(), name.trim().take(120))
        require(mix.name.isNotBlank())
        db.withTransaction {
            dao.save(mix)
            dao.add(mix.id, items)
        }
        return mix
    }

    private suspend fun releaseCover(uri: String?) {
        if (uri == null || dao.mixes().first().any { it.cover == uri } || uri in settings.read()[Pref.folders]) return
        try {
            context.contentResolver.releasePersistableUriPermission(uri.toUri(), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Android already revoked this grant.
        }
    }

    suspend fun setCover(id: String, uri: Uri) {
        val previous = db.withTransaction {
            val mix = checkNotNull(dao.mix(id))
            context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            dao.save(mix.copy(cover = uri.toString()))
            mix.cover
        }
        releaseCover(previous)
    }

    suspend fun delete(mix: Mix) {
        val cover = db.withTransaction {
            val saved = dao.mix(mix.id)
            dao.clearMix(mix.id)
            dao.deleteMix(mix.id)
            saved?.cover
        }
        releaseCover(cover)
    }

    suspend fun clearHistory() = db.withTransaction {
        historyRevision.incrementAndGet()
        dao.clearDays()
        dao.clearDayTracks()
        dao.clearPlays()
    }
}
