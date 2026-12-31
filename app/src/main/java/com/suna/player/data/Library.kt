package com.suna.player.data

import androidx.room.*
import com.suna.player.domain.likelyMusicVideo
import com.suna.player.domain.searchable
import kotlinx.coroutines.flow.Flow

@Entity(indices = [Index("source"), Index("folder"), Index("artist"), Index("album"), Index("added")])
data class Media(
    @PrimaryKey val uri: String,
    val source: String,
    val file: String,
    val folder: String,
    val video: Boolean,
    val title: String = file.substringBeforeLast('.'),
    val artist: String = "",
    val album: String = "",
    val genre: String = "",
    val duration: Long = 0,
    val size: Long = 0,
    val added: Long = 0,
    val modified: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0,
    val mime: String = "",
    val track: Int = 0,
    val available: Boolean = true,
)

@Entity(indices = [Index("lastPlayed"), Index("favorite")])
data class Mark(
    @PrimaryKey val uri: String,
    val favorite: Boolean = false,
    val musicVideo: Boolean? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val hidden: Boolean = false,
    val lastPlayed: Long = 0,
    val plays: Int = 0,
)

data class Item(val media: Media, val mark: Mark = Mark(media.uri)) {
    val uri get() = media.uri
    val title = mark.title ?: media.title.ifBlank { media.file }
    val artist = mark.artist ?: media.artist.ifBlank { "Unknown artist" }
    val album = mark.album ?: media.album.ifBlank { "Unknown album" }
    val video get() = media.video
    val musicVideo = video && (mark.musicVideo ?: likelyMusicVideo(media.file, media.folder, media.duration, media.artist))
    val duration get() = media.duration
    val credit get() = when {
        media.online -> "${provider.label} · $artist"
        media.artist.isBlank() && mark.artist == null && video -> media.folder.trimEnd('/').substringAfterLast('/')
        else -> artist
    }
    val terms by lazy(LazyThreadSafetyMode.PUBLICATION) {
        searchable("$title $artist $album " + media.genre + " " + media.folder + " " + media.file)
    }
}

@Entity
data class Mix(@PrimaryKey val id: String, val name: String, val cover: String? = null)

@Entity(primaryKeys = ["mix", "uri"], indices = [Index("mix", "rank")])
data class Entry(val mix: String, val uri: String, val rank: Int)

@Entity(primaryKeys = ["uri", "position"])
data class Bookmark(val uri: String, val position: Long, val label: String)

@Entity
data class Resume(@PrimaryKey val uri: String, val position: Long)

@Entity
data class QueueRow(@PrimaryKey val rank: Int, val uri: String, val shuffleRank: Int? = null)

@Entity
data class Playback(
    @PrimaryKey val id: Int = 1, val current: Int = 0, val position: Long = 0,
    val shuffle: Boolean = false, val repeatMode: Int = 0, val listen: Boolean = false,
)

@Entity
data class Daily(@PrimaryKey val day: String, val seconds: Long)

/** Optional day totals by recording. No playback event log or time-of-day trail. */
@Entity(primaryKeys = ["day", "uri"], indices = [Index("uri")])
data class DayTrack(val day: String, val uri: String, val seconds: Long)

@Entity
data class ScanPoint(@PrimaryKey val source: String, val version: String, val generation: Long)

@Entity
data class Sidecar(@PrimaryKey val uri: String, val lyrics: String)

@Dao
abstract class LibraryDao {
    @Query("SELECT * FROM Media WHERE available = 1 ORDER BY added DESC, uri")
    abstract fun library(): Flow<List<Media>>
    // Build the stream library from actual references. Searching or playing a long mix must
    // never populate the local Media table with a second, permanent browsing history.
    @Query("""
        SELECT uri FROM Entry WHERE (uri GLOB 'audius:*' OR uri GLOB 'youtube:*')
        UNION SELECT uri FROM QueueRow WHERE (uri GLOB 'audius:*' OR uri GLOB 'youtube:*')
        UNION SELECT uri FROM Mark WHERE (uri GLOB 'audius:*' OR uri GLOB 'youtube:*') AND (favorite OR lastPlayed > 0)
        UNION SELECT uri FROM Bookmark WHERE (uri GLOB 'audius:*' OR uri GLOB 'youtube:*')
        UNION SELECT uri FROM Sidecar WHERE (uri GLOB 'audius:*' OR uri GLOB 'youtube:*')
        UNION SELECT uri FROM DayTrack WHERE (uri GLOB 'audius:*' OR uri GLOB 'youtube:*')
    """)
    abstract fun streamIds(): Flow<List<String>>
    @Query("SELECT * FROM StreamTitle")
    abstract fun streamTitles(): Flow<List<StreamTitle>>
    @Query("SELECT * FROM StreamTitle")
    abstract suspend fun readStreamTitles(): List<StreamTitle>
    @Upsert abstract suspend fun saveStreamTitles(labels: List<StreamTitle>)
    @Query("DELETE FROM StreamTitle WHERE uri IN (:uris)")
    abstract suspend fun deleteStreamTitles(uris: List<String>)
    @Query("SELECT * FROM Media WHERE available = 1 AND source = :source")
    abstract suspend fun files(source: String): List<Media>
    @Query("SELECT * FROM Media WHERE uri = :uri")
    abstract suspend fun file(uri: String): Media?
    @Query("SELECT DISTINCT source FROM Media WHERE available = 1")
    abstract suspend fun sources(): List<String>
    @Upsert abstract suspend fun store(files: List<Media>)
    @Query("UPDATE Media SET available = 0 WHERE source = :source AND available = 1")
    abstract suspend fun invalidate(source: String)
    @Query("UPDATE Media SET available = 0 WHERE uri IN (:uris)")
    abstract suspend fun missing(uris: List<String>)
    @Query("SELECT * FROM ScanPoint WHERE source = :source")
    abstract suspend fun checkpoint(source: String): ScanPoint?
    @Upsert abstract suspend fun checkpoint(point: ScanPoint)
    @Query("DELETE FROM ScanPoint WHERE source = :source")
    abstract suspend fun reset(source: String)

    @Transaction
    open suspend fun applyScan(changed: List<Media>, removed: List<String>, point: ScanPoint) {
        if (changed.isNotEmpty()) store(changed)
        removed.chunked(500).forEach { missing(it) }
        if (changed.any { it.onCard() }) reconnect(point.source)
        checkpoint(point)
    }

    @Query("""
        SELECT * FROM Media WHERE source = :source AND uri IN (
            SELECT uri FROM Mark UNION ALL SELECT uri FROM Entry UNION ALL
            SELECT uri FROM Bookmark UNION ALL SELECT uri FROM Sidecar UNION ALL
            SELECT uri FROM Resume UNION ALL SELECT uri FROM QueueRow UNION ALL SELECT uri FROM DayTrack
        )
    """)
    protected abstract suspend fun referenced(source: String): List<Media>
    @Query("UPDATE Mark SET uri = :current WHERE uri = :old")
    protected abstract suspend fun moveMark(old: String, current: String)
    @Query("UPDATE Entry SET uri = :current WHERE uri = :old")
    protected abstract suspend fun moveEntries(old: String, current: String)
    @Query("UPDATE Bookmark SET uri = :current WHERE uri = :old")
    protected abstract suspend fun moveBookmarks(old: String, current: String)
    @Query("UPDATE Sidecar SET uri = :current WHERE uri = :old")
    protected abstract suspend fun moveLyrics(old: String, current: String)
    @Query("UPDATE Resume SET uri = :current WHERE uri = :old")
    protected abstract suspend fun movePosition(old: String, current: String)
    @Query("UPDATE DayTrack SET uri = :current WHERE uri = :old")
    protected abstract suspend fun moveDayTracks(old: String, current: String)
    @Query("UPDATE QueueRow SET uri = :current WHERE uri = :old")
    protected abstract suspend fun moveQueueRows(old: String, current: String)

    // Run inside applyScan, after both sides of the mount change are visible.
    private suspend fun reconnect(source: String) {
        val saved = referenced(source)
        if (saved.none { !it.available && it.onCard() }) return
        for ((old, current) in cardReconnections(saved, files(source))) {
            moveMark(old, current)
            moveEntries(old, current)
            moveBookmarks(old, current)
            moveLyrics(old, current)
            movePosition(old, current)
            moveQueueRows(old, current)
            moveDayTracks(old, current)
        }
    }

    @Transaction
    open suspend fun disconnect(source: String) {
        invalidate(source)
        reset(source)
    }

    @Query("SELECT * FROM Mark")
    abstract fun marks(): Flow<List<Mark>>
    @Query("SELECT * FROM Mark WHERE uri = :uri")
    abstract suspend fun mark(uri: String): Mark?
    @Query("SELECT * FROM Mark WHERE uri = :uri")
    abstract fun observeMark(uri: String): Flow<Mark?>
    @Upsert abstract suspend fun save(mark: Mark)
    @Query("UPDATE Mark SET plays = 0, lastPlayed = 0")
    abstract suspend fun clearPlays()
    @Query("SELECT * FROM Daily ORDER BY day DESC")
    abstract fun days(): Flow<List<Daily>>
    @Upsert abstract suspend fun save(day: Daily)
    @Query("SELECT seconds FROM Daily WHERE day = :day")
    abstract suspend fun seconds(day: String): Long?
    @Query("DELETE FROM Daily") abstract suspend fun clearDays()
    @Query("SELECT * FROM DayTrack WHERE day = :day ORDER BY seconds DESC, uri")
    abstract fun dayTracks(day: String): Flow<List<DayTrack>>
    @Query("SELECT seconds FROM DayTrack WHERE day = :day AND uri = :uri")
    abstract suspend fun daySeconds(day: String, uri: String): Long?
    @Upsert abstract suspend fun save(row: DayTrack)
    @Query("DELETE FROM DayTrack WHERE day < :cutoff")
    abstract suspend fun trimDayTracks(cutoff: String)
    @Query("DELETE FROM DayTrack") abstract suspend fun clearDayTracks()
    @Query("SELECT * FROM Sidecar WHERE uri = :uri")
    abstract suspend fun lyrics(uri: String): Sidecar?
    @Query("SELECT uri FROM Sidecar") abstract suspend fun sidecarIds(): List<String>
    @Query("SELECT * FROM Sidecar WHERE uri = :uri")
    abstract fun observeLyrics(uri: String): Flow<Sidecar?>
    @Upsert abstract suspend fun save(sidecar: Sidecar)
    @Query("SELECT * FROM Bookmark ORDER BY position")
    abstract fun bookmarks(): Flow<List<Bookmark>>
    @Upsert abstract suspend fun save(bookmark: Bookmark)
    @Delete abstract suspend fun remove(bookmark: Bookmark)

    @Query("SELECT * FROM Mix ORDER BY name COLLATE NOCASE")
    abstract fun mixes(): Flow<List<Mix>>
    @Query("SELECT * FROM Mix WHERE id = :id")
    abstract suspend fun mix(id: String): Mix?
    @Query("SELECT * FROM Entry ORDER BY rank")
    abstract fun entries(): Flow<List<Entry>>
    @Query("SELECT * FROM Entry WHERE mix = :id ORDER BY rank")
    abstract suspend fun members(id: String): List<Entry>
    @Upsert abstract suspend fun save(mix: Mix)
    @Upsert abstract suspend fun saveEntries(entries: List<Entry>)
    @Query("DELETE FROM Mix WHERE id = :id") abstract suspend fun deleteMix(id: String)
    @Query("DELETE FROM Entry WHERE mix = :id") abstract suspend fun clearMix(id: String)
    @Query("DELETE FROM Entry WHERE mix = :id AND uri IN (:uris)")
    abstract suspend fun removeEntries(id: String, uris: List<String>)

    @Transaction
    open suspend fun add(id: String, uris: List<String>) {
        checkNotNull(mix(id)) { "Playlist no longer exists" }
        val old = members(id)
        val current = old.mapTo(hashSetOf()) { it.uri }
        val start = (old.lastOrNull()?.rank ?: -1) + 1
        saveEntries(uris.filter(current::add).mapIndexed { i, uri -> Entry(id, uri, start + i) })
    }

    /** Keep every missing, filtered or unmounted entry in its original slot. */
    @Transaction
    open suspend fun moveInPlaylist(id: String, from: String, to: String, visible: Set<String>): Boolean {
        val rows = members(id).filter { it.uri in visible }
        val start = rows.indexOfFirst { it.uri == from }
        val end = rows.indexOfFirst { it.uri == to }
        if (start < 0 || end < 0 || start == end) return false
        val affected = minOf(start, end)..maxOf(start, end)
        // Assign the existing ranks to the new URI order. The transaction stays valid
        // with gaps in the ranks after deletion, and writes only the changed interval.
        val step = if (start < end) 1 else -1
        saveEntries(affected.map { index ->
            val item = if (index == end) rows[start] else rows[index + step]
            item.copy(rank = rows[index].rank)
        })
        return true
    }

    @Query("SELECT * FROM Playback LIMIT 1") abstract suspend fun playback(): Playback?
    @Query("SELECT * FROM QueueRow ORDER BY rank") abstract suspend fun queue(): List<QueueRow>
    @Query("SELECT EXISTS(SELECT 1 FROM QueueRow)") abstract suspend fun hasQueue(): Boolean
    @Query("DELETE FROM QueueRow") abstract suspend fun clearQueue()
    @Insert abstract suspend fun insertQueue(rows: List<QueueRow>)
    @Upsert abstract suspend fun save(playback: Playback)
    @Upsert abstract suspend fun save(resume: Resume)
    @Upsert abstract suspend fun savePositions(positions: List<Resume>)
    @Query("SELECT position FROM Resume WHERE uri = :uri")
    abstract suspend fun position(uri: String): Long?
    @Query("SELECT * FROM Resume WHERE position > 0") abstract fun positions(): Flow<List<Resume>>

    @Transaction
    open suspend fun snapshot(rows: List<QueueRow>?, state: Playback?, positions: List<Resume>) {
        if (rows != null) {
            clearQueue()
            insertQueue(rows)
        }
        if (state != null) save(state)
        if (positions.isNotEmpty()) savePositions(positions)
    }
}

@Database(
    entities = [Media::class, Mark::class, Mix::class, Entry::class, Bookmark::class,
        QueueRow::class, Playback::class, Resume::class, Daily::class, DayTrack::class, ScanPoint::class, Sidecar::class,
        StreamTitle::class],
    version = 4, exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class SunaDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao
}
