package com.suna.player.data

import android.util.JsonWriter
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import java.io.ByteArrayOutputStream

internal const val MAX_BACKUP_BYTES = 16 * 1024 * 1024

/** Limit the serialized bytes before opening an external document or holding every lyric in memory. */
private class BackupBytes : ByteArrayOutputStream() {
    override fun write(bytes: ByteArray, off: Int, len: Int) {
        require(len <= MAX_BACKUP_BYTES - size())
        super.write(bytes, off, len)
    }
    override fun write(value: Int) {
        require(size() < MAX_BACKUP_BYTES)
        super.write(value)
    }
}

internal suspend fun Catalog.backup(): ByteArray {
    val allowed = currentGrants()
    val bytes = BackupBytes()
    db.withTransaction {
        val indexed = dao.library().first().filter(allowed::allows).associateBy(Media::uri)
        val marks = dao.marks().first().associateBy(Mark::uri)
        val captions = dao.sidecarIds().toSet()
        val bookmarks = dao.bookmarks().first().groupBy(Bookmark::uri)
        val positions = dao.positions().first().associate { it.uri to it.position }
        val members = dao.entries().first().filter { it.uri in indexed }.groupBy(Entry::mix, Entry::uri)
        val listed = members.values.flatMapTo(hashSetOf()) { it }

        JsonWriter(bytes.writer()).use { out ->
            out.beginObject().name("suna").value(1L).name("media").beginArray()
            for ((id, file) in indexed) {
                val personal = marks[id]
                if (personal == null && id !in captions && id !in bookmarks && id !in listed && id !in positions) continue
                out.beginObject().name("uri").value(id).name("folder").value(file.folder)
                    .name("file").value(file.file).name("bytes").value(file.size.coerceAtLeast(0))
                personal?.let { out.name("mark").mark(it) }
                if (id in captions) out.name("lyrics").value(dao.lyrics(id)?.lyrics)
                positions[id]?.let { out.name("position").value(it) }
                out.name("bookmarks").beginArray()
                for (point in bookmarks[id].orEmpty()) out.value(point.position)
                out.endArray().endObject()
            }
            out.endArray().name("playlists").beginArray()
            for (mix in dao.mixes().first()) {
                out.beginObject().name("name").value(mix.name).name("items").beginArray()
                for (id in members[mix.id].orEmpty()) out.value(id)
                out.endArray().endObject()
            }
            out.endArray().name("days").beginArray()
            for (row in dao.days().first()) {
                out.beginObject().name("day").value(row.day).name("seconds").value(row.seconds).endObject()
            }
            out.endArray().endObject()
        }
    }
    return bytes.toByteArray()
}

private fun JsonWriter.mark(mark: Mark) {
    beginObject().name("favorite").value(mark.favorite).name("hidden").value(mark.hidden)
        .name("plays").value(mark.plays.toLong()).name("last").value(mark.lastPlayed)
    mark.musicVideo?.let { name("musicVideo").value(it) }
    mark.title?.let { name("title").value(it) }
    mark.artist?.let { name("artist").value(it) }
    mark.album?.let { name("album").value(it) }
    endObject()
}
