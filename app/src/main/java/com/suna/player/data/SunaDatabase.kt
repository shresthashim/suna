package com.suna.player.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase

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
