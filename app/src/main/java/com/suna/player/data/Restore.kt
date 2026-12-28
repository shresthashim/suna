package com.suna.player.data

import android.util.JsonReader
import android.util.JsonToken
import androidx.room.withTransaction
import com.suna.player.domain.formatTime
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.UUID

data class RestoreResult(val media: Int, val missing: Int, val playlists: Int)

private inline fun JsonReader.fields(block: (String) -> Unit): Set<String> {
    val seen = mutableSetOf<String>()
    beginObject()
    while (hasNext()) {
        val key = nextName()
        require(seen.add(key))
        block(key)
    }
    endObject()
    return seen
}

private inline fun JsonReader.elements(block: () -> Unit) {
    beginArray()
    while (hasNext()) block()
    endArray()
}

private fun JsonReader.text(max: Int = 8192): String {
    require(peek() == JsonToken.STRING)
    return nextString().also { require(it.length <= max) }
}

private fun JsonReader.amount(): Long {
    require(peek() == JsonToken.NUMBER)
    return nextString().toLong().also { require(it >= 0) }
}

private fun JsonReader.mark(): Mark {
    var mark = Mark("")
    val fields = fields { key ->
        mark = when (key) {
            "favorite" -> mark.copy(favorite = nextBoolean())
            "hidden" -> mark.copy(hidden = nextBoolean())
            "musicVideo" -> mark.copy(musicVideo = nextBoolean())
            "title" -> mark.copy(title = text(256))
            "artist" -> mark.copy(artist = text(256))
            "album" -> mark.copy(album = text(256))
            "last" -> mark.copy(lastPlayed = amount().coerceAtMost(System.currentTimeMillis()))
            "plays" -> mark.copy(plays = amount().coerceAtMost(100_000_000).toInt())
            else -> error("Unknown mark")
        }
    }
    require(fields.containsAll(listOf("favorite", "hidden", "last", "plays")))
    return mark
}

private class RestoredFile(input: JsonReader) {
    var source = ""
    var folder = ""
    var name = ""
    var bytes = 0L
    var mark: Mark? = null
    var lyrics: String? = null
    var position: Long? = null
    val points = mutableListOf<Long>()

    init {
        val fields = input.fields { key ->
            when (key) {
                "uri" -> source = input.text()
                "folder" -> folder = input.text()
                "file" -> name = input.text()
                "bytes" -> bytes = input.amount()
                "mark" -> mark = input.mark()
                "lyrics" -> lyrics = input.text(524288)
                "position" -> position = input.amount()
                "bookmarks" -> input.elements {
                    require(points.size < 100_000)
                    points.add(input.amount())
                }
                else -> error("Unknown media field")
            }
        }
        require(source.startsWith("content://") && name.isNotBlank())
        require(fields.containsAll(listOf("folder", "bytes", "bookmarks")))
    }

    suspend fun applyTo(dao: LibraryDao, file: Media) {
        val id = file.uri
        val duration = file.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        mark?.let { dao.save(it.copy(uri = id)) }
        lyrics?.let { dao.save(Sidecar(id, it)) }
        position?.let { dao.save(Resume(id, it.coerceAtMost(duration))) }
        for (time in points) if (time <= duration) dao.save(Bookmark(id, time, formatTime(time)))
    }
}

private fun JsonReader.playlist(): Pair<String, List<String>> {
    var name = ""
    val ids = mutableListOf<String>()
    val fields = fields { key ->
        when (key) {
            "name" -> name = text(140).trim()
            "items" -> elements {
                val id = text()
                require(id.startsWith("content://"))
                ids.add(id)
            }
            else -> error("Unknown playlist field")
        }
    }
    require(name.isNotBlank() && "items" in fields)
    return name to ids
}

private fun JsonReader.day(): Daily {
    var day = ""
    var seconds = 0L
    val fields = fields { key ->
        when (key) {
            "day" -> day = LocalDate.parse(text(10)).toString()
            "seconds" -> seconds = amount().coerceAtMost(90_000L)
            else -> error("Unknown day field")
        }
    }
    require(day.isNotEmpty() && "seconds" in fields)
    return Daily(day, seconds)
}

/** One transaction includes parsing the final row. No input URI is ever opened or inserted. */
internal suspend fun Catalog.restore(data: String): RestoreResult {
    require(data.length <= MAX_BACKUP_BYTES)
    val allowed = currentGrants()
    return db.withTransaction {
        val local = dao.library().first().filter(allowed::allows)
        val byId = local.associateBy(Media::uri)
        val byPath = local.groupBy { Triple(it.folder, it.file, it.size) }
        val incoming = mutableSetOf<String>()
        val resolved = hashMapOf<String, String>()
        val mixes = mutableListOf<Pair<String, List<String>>>()
        JsonReader(data.reader()).use { reader ->
            val fields = reader.fields { key ->
                when (key) {
                    "suna" -> require(reader.amount() == 1L)
                    "media" -> reader.elements {
                        val row = RestoredFile(reader)
                        require(incoming.add(row.source))
                        val match = byId[row.source]?.takeIf {
                            it.folder == row.folder && it.file == row.name && it.size == row.bytes
                        } ?: byPath[Triple(row.folder, row.name, row.bytes)]?.singleOrNull()
                        if (match != null) {
                            resolved[row.source] = match.uri
                            row.applyTo(dao, match)
                        }
                    }
                    "playlists" -> reader.elements { mixes.add(reader.playlist()) }
                    "days" -> reader.elements {
                        val day = reader.day()
                        if (day.seconds > (dao.seconds(day.day) ?: 0)) dao.save(day)
                    }
                    else -> error("Unknown backup format")
                }
            }
            require(fields.containsAll(listOf("suna", "media", "playlists")))
            require(reader.peek() == JsonToken.END_DOCUMENT)
        }
        for ((name, members) in mixes) {
            val mix = Mix(UUID.randomUUID().toString(), name)
            dao.save(mix)
            dao.add(mix.id, members.mapNotNull(resolved::get))
        }
        RestoreResult(resolved.size, incoming.size - resolved.size, mixes.size)
    }
}
