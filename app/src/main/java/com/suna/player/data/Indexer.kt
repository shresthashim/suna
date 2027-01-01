package com.suna.player.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as Columns
import android.provider.MediaStore.Audio.AudioColumns as Audio
import android.provider.MediaStore.Audio.Genres
import android.webkit.MimeTypeMap
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Access(val audio: Boolean, val video: Boolean, val partial: Boolean) {
    val any get() = audio || video || partial
    val full get() = audio && video
}

fun permissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

fun Context.access(): Access = accessForGrants(permissions().map {
    checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
})

internal fun accessForGrants(grants: List<Boolean>): Access {
    val video = grants.getOrElse(1) { grants[0] }
    return Access(grants.first(), video, !video && grants.getOrNull(2) == true)
}

data class Scan(
    val busy: Boolean = false,
    val problem: String? = null,
    val complete: Boolean = false,
    val offlineTrees: Set<String> = emptySet(),
)

class Indexer(private val context: Context, private val dao: LibraryDao) {
    private val _status = MutableStateFlow(Scan())
    val status = _status.asStateFlow()
    private val _grants = MutableStateFlow<Grants?>(null)
    internal val grants = _grants.asStateFlow()
    private val resolver = context.contentResolver
    private val lock = Mutex()
    private val dirtyTrees = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    fun treeChanged(key: String) { dirtyTrees.add(key) }
    private val scannedTrees = mutableMapOf<String, Long?>()
    private val legacyUpdates = mutableMapOf<String, Long>()

    suspend fun scan(options: Options, force: Boolean = false, change: Boolean = false) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                _status.value = Scan(busy = true, offlineTrees = status.value.offlineTrees)
                val sources = mutableSetOf<String>()
                var issue: String? = null
                suspend fun attempt(source: String, block: suspend () -> Unit) {
                    sources += source
                    try {
                        block()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: SecurityException) {
                        _grants.value = grants.value?.without(source)
                        dao.disconnect(source)
                        scannedTrees.remove(source)
                        issue = "Storage access changed. Review folders and permissions in Settings."
                    } catch (error: Exception) {
                        issue = "A folder couldn't be read. Check the drive and refresh."
                    }
                }
                try {
                    val volumes = context.volumes()
                    val allowed = context.grants(options, volumes)
                    _grants.value = allowed
                    for (volume in volumes) {
                        for (video in listOf(false, true)) {
                            val key = "store:$volume:$video"
                            if (key !in allowed.sources) continue
                            val selection = if (video) allowed.selectedVideos else allowed.selectedAudio
                            attempt(key) {
                                indexVolume(key, volume, video, selection, force, change)
                            }
                        }
                    }
                    for (tree in options[Pref.folders]) {
                        if (tree in allowed.offlineTrees) {
                            scannedTrees.remove(tree)
                            continue
                        }
                        attempt(tree) {
                            if (tree !in allowed.sources) throw SecurityException()
                            val generation = treeGeneration(tree, volumes)
                            if (force || tree !in scannedTrees || tree in dirtyTrees || generation != scannedTrees[tree]) {
                                dirtyTrees.remove(tree)
                                try {
                                    indexTree(tree)
                                    scannedTrees[tree] = generation
                                } catch (failure: Exception) {
                                    scannedTrees.remove(tree)
                                    throw failure
                                }
                            }
                        }
                    }
                    (dao.sources() - sources - AUDIUS - YOUTUBE).forEach {
                        dao.disconnect(it)
                        scannedTrees.remove(it)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    _grants.value = Grants(emptySet())
                    issue = "Couldn't refresh the library. Try again when storage is available."
                } finally {
                    _status.value = Scan(problem = issue, complete = true, offlineTrees = grants.value?.offlineTrees.orEmpty())
                }
            }
        }

    private suspend fun indexVolume(
        key: String, volume: String, video: Boolean, selection: Set<String>?, force: Boolean, change: Boolean,
    ) {
        val partial = selection != null
        val base = if (video) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Audio.Media.getContentUri(volume)
        val old = dao.checkpoint(key)
        val version: String
        val generation: Long
        if (Build.VERSION.SDK_INT >= 30) {
            version = MediaStore.getVersion(context, volume) + ":$partial:2"
            generation = MediaStore.getGeneration(context, volume)
            if (!force && !partial && old?.version == version && old.generation == generation) return
        } else {
            val now = android.os.SystemClock.elapsedRealtime()
            version = "legacy:$partial"
            if (!partial && !force && !change && old?.version == version &&
                now - (legacyUpdates[key] ?: -60_000L) < 60_000L) return
            generation = 0
        }
        val previous = dao.files(key).associateBy { it.uri }
        val genres = if (!video && Build.VERSION.SDK_INT < 30) legacyGenres(volume) else emptyMap()
        val incremental = Build.VERSION.SDK_INT >= 30 && !force && !partial && old != null &&
            old.version == version && old.generation <= generation
        val projection = buildList {
            addAll(listOf(Columns._ID, Columns.DISPLAY_NAME, Columns.MIME_TYPE, Columns.SIZE,
                Columns.DATE_ADDED, Columns.DATE_MODIFIED, Columns.TITLE, "duration", "artist", "album"))
            if (video) addAll(listOf(Columns.WIDTH, Columns.HEIGHT)) else add(Audio.TRACK)
            if (Build.VERSION.SDK_INT >= 29) add(Columns.RELATIVE_PATH) else add(Columns.DATA)
            if (Build.VERSION.SDK_INT >= 30) {
                add(Columns.BITRATE)
                if (!video) add(Audio.GENRE)
            }
        }.toTypedArray()

        val alive = hashSetOf<String>()
        val skipped = hashSetOf<String>()
        val changes = arrayListOf<Media>()
        val where = when {
            incremental -> Columns.GENERATION_MODIFIED + " > ?"
            partial && !video && Build.VERSION.SDK_INT >= 29 -> Columns.RELATIVE_PATH + " = ?"
            else -> null
        }
        val args = when {
            incremental -> arrayOf(old.generation.toString())
            where != null -> arrayOf("$MUSIC_DOWNLOADS/")
            else -> null
        }
        val cursor = resolver.query(base, projection, where, args, null) ?: error("No media cursor")
        cursor.use { c ->
            val columns = c.columnNames.withIndex().associate { it.value to it.index }
            fun str(name: String): String = columns[name]?.let { c.getString(it) }.orEmpty()
                .takeUnless { it == "<unknown>" }.orEmpty()
            fun num(name: String): Long = columns[name]?.let { c.getLong(it) } ?: 0
            while (c.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val id = num(Columns._ID)
                val uri = ContentUris.withAppendedId(base, id).toString()
                if (selection != null && uri !in selection) continue
                val file = str(Columns.DISPLAY_NAME).ifBlank { "Untitled" }
                if (isPlaylist(file, str(Columns.MIME_TYPE))) {
                    skipped.add(uri)
                    continue
                }
                alive.add(uri)
                val folder = if (Build.VERSION.SDK_INT >= 29) str(Columns.RELATIVE_PATH).trimEnd('/')
                    else str(Columns.DATA).substringBeforeLast('/').removePrefix("/storage/emulated/0/")
                val row = Media(
                    uri, key, file, folder, video, str(Columns.TITLE).ifBlank { file.substringBeforeLast('.') },
                    str("artist"), str("album"), when {
                        video -> ""
                        Build.VERSION.SDK_INT >= 30 -> str(Audio.GENRE)
                        genres != null -> genres[id].orEmpty()
                        else -> previous[uri]?.genre.orEmpty()
                    },
                    num("duration"), num(Columns.SIZE), num(Columns.DATE_ADDED), num(Columns.DATE_MODIFIED),
                    num(Columns.WIDTH).toInt(), num(Columns.HEIGHT).toInt(),
                    if (Build.VERSION.SDK_INT >= 30) num(Columns.BITRATE).toInt() else 0,
                    str(Columns.MIME_TYPE), num(Audio.TRACK).toInt(),
                )
                if (row != previous[uri]) changes.add(row)
            }
        }
        // Generation queries omit deletions. Reconcile only IDs on a changed volume.
        if (incremental) {
            alive.clear()
            val ids = resolver.query(base, arrayOf(Columns._ID), null, null, null) ?: error("No IDs")
            ids.use { while (it.moveToNext()) alive.add(ContentUris.withAppendedId(base, it.getLong(0)).toString()) }
            alive.removeAll(skipped)
        }
        dao.applyScan(changes.filter { it.uri in alive }, previous.keys.filterNot(alive::contains),
            ScanPoint(key, version, generation))
        legacyUpdates[key] = android.os.SystemClock.elapsedRealtime()
    }

    // Before API 30 the audio table has no genre column. Read memberships
    // per genre on this volume so we never have to open every recording.
    private suspend fun legacyGenres(volume: String): Map<Long, String>? {
        val names = Genres.getContentUri(volume)
        val labels = arrayOf(Genres._ID, Genres.NAME)
        val members = arrayOf(Genres.Members.AUDIO_ID)
        val result = hashMapOf<Long, String>()
        try {
            val rows = resolver.query(names, labels, null, null, Genres._ID + " ASC") ?: return null
            rows.use { cursor ->
                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val genre = cursor.getString(1)?.trim().orEmpty()
                    if (genre.isEmpty() || genre == "<unknown>") continue
                    val uri = Genres.Members.getContentUri(volume, cursor.getLong(0))
                    val tracks = resolver.query(uri, members, null, null, null) ?: return null
                    tracks.use {
                        while (it.moveToNext()) {
                            currentCoroutineContext().ensureActive()
                            result.putIfAbsent(it.getLong(0), genre)
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // Some vendor providers omit genre tables. Keep the previous labels
            // while still indexing the audio rows the provider can return.
            return null
        }
        return result
    }

    // A document grant and a MediaStore permission are independent. A local volume's
    // generation tells us whether to revisit the granted tree after returning to the app.
    private fun treeGeneration(tree: String, available: Set<String>): Long? {
        if (Build.VERSION.SDK_INT < 30) return null
        val id = volume(tree) ?: return null
        val name = if (id == "primary") MediaStore.VOLUME_EXTERNAL_PRIMARY else id
        if (name !in available) return null
        return try {
            MediaStore.getGeneration(context, name)
        } catch (_: RuntimeException) { null }
    }

    private suspend fun indexTree(key: String) {
        val tree = key.toUri()
        val root = DocumentsContract.getTreeDocumentId(tree)
        val dirs = ArrayDeque(listOf(root to root.substringAfter(':').trim('/')))
        val visited = hashSetOf<String>()
        val old = dao.files(key).associateBy { it.uri }
        val found = hashSetOf<String>()
        val changes = arrayListOf<Media>()
        val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        while (dirs.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (parent, folder) = dirs.removeFirst()
            if (!visited.add(parent)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            val cursor: Cursor = resolver.query(children, projection, null, null, null) ?: error("Missing tree")
            cursor.use {
                // A provider may return a temporary partial listing while loading. Never
                // turn it into deletions of previously indexed recordings.
                check(!it.extras.getBoolean(DocumentsContract.EXTRA_LOADING))
                while (it.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val id = it.getString(0) ?: continue
                    val name = it.getString(1) ?: continue
                    val mime = it.getString(2).orEmpty()
                    if (mime == Document.MIME_TYPE_DIR) {
                        dirs.add(id to "$folder/$name".trim('/'))
                        continue
                    }
                    val type = supportedType(name, mime) ?: continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
                    if (!found.add(uri)) continue
                    val bytes = it.getLong(3)
                    val modified = it.getLong(4)
                    val cached = old[uri]
                    if (cached != null && cached.modified == modified && cached.size == bytes &&
                        cached.file == name && cached.folder == folder && modified > 0) continue
                    val item = Media(uri, key, name, folder, type.startsWith("video/"), size = bytes,
                        added = modified / 1000, modified = modified, mime = type)
                    changes.add(enrich(item))
                }
            }
        }
        dao.applyScan(changes, old.keys.filterNot(found::contains), ScanPoint(key, "tree", 0))
    }

    private fun enrich(item: Media): Media {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, item.uri.toUri())
            fun meta(key: Int) = retriever.extractMetadata(key).orEmpty()
            item.copy(
                    title = meta(MediaMetadataRetriever.METADATA_KEY_TITLE).ifBlank { item.title },
                    artist = meta(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                    album = meta(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                    genre = meta(MediaMetadataRetriever.METADATA_KEY_GENRE),
                    duration = meta(MediaMetadataRetriever.METADATA_KEY_DURATION).toLongOrNull() ?: 0,
                    width = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toIntOrNull() ?: 0,
                    height = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toIntOrNull() ?: 0,
                    bitrate = meta(MediaMetadataRetriever.METADATA_KEY_BITRATE).toIntOrNull() ?: 0,
            )
        } catch (error: RuntimeException) {
            item // Unknown or corrupt container. Keep the file discoverable and report playback errors.
        } finally {
            retriever.release()
        }
    }
}

private val playlistExtensions = setOf("m3u", "m3u8", "pls", "xspf", "cue")
internal fun isPlaylist(name: String, mime: String) =
    name.substringAfterLast('.', "").lowercase() in playlistExtensions ||
        mime.contains("mpegurl", ignoreCase = true) || mime.equals("audio/x-scpls", ignoreCase = true)

internal fun supportedType(name: String, mime: String): String? {
    val ext = name.substringAfterLast('.', "").lowercase()
    if (isPlaylist(name, mime)) return null
    if (mime.startsWith("audio/") || mime.startsWith("video/")) return mime
    return when (ext) {
        "mp3", "flac", "aac", "m4a", "ogg", "opus", "wav", "alac", "wma", "aiff", "mka" ->
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "audio/$ext"
        "mp4", "mkv", "webm", "avi", "mov", "mpeg", "mpg", "m4v", "3gp", "ts" ->
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "video/$ext"
        else -> null
    }
}
