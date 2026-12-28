package com.suna.player.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
private fun JSONArray.strings() = (0 until length()).map { getString(it) }

/** Imports can only refer to accessible local files already present in this index. */
fun parsePlaylist(text: String, items: List<Item>): List<Item> {
    val ids = items.associateBy(Item::uri)
    val paths = items.groupBy { (it.media.folder.trim('/') + "/" + it.media.file).trimStart('/').lowercase() }
        .mapValues { it.value.singleOrNull() }
    val names = items.groupBy { it.media.file.lowercase() }.mapValues { it.value.singleOrNull() }
    return text.removePrefix("\uFEFF").lineSequence().map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith('#') }.mapNotNull { line ->
            if (line.startsWith("content://")) return@mapNotNull ids[line]
            if ("://" in line && !line.startsWith("file://")) return@mapNotNull null
            val clean = line.replace('\\', '/').removePrefix("file://").removePrefix("/storage/emulated/0/")
                .removePrefix("./").trimStart('/').lowercase()
            paths[clean] ?: names[clean.substringAfterLast('/')]
        }.distinctBy(Item::uri).toList()
}

fun m3u(items: List<Item>) = buildString {
    appendLine("#EXTM3U")
    for (item in items) {
        appendLine("#EXTINF:" + (item.duration / 1000) + "," +
            (item.artist + " - " + item.title).replace('\n',' ').replace('\r',' '))
        val path = item.media.folder.trim('/') + "/" + item.media.file
        appendLine(path.replace('\n',' ').replace('\r',' '))
    }
}

private fun JSONObject.optional(key: String) = if (isNull(key)) null else getString(key).take(256)
private fun Media.identity() = JSONObject().put("uri", uri).put("folder", folder).put("file", file).put("bytes", size)

suspend fun Catalog.backup(): String {
    val allowed = currentGrants()
    return db.withTransaction { backup(allowed) }
}

private suspend fun Catalog.backup(allowed: Grants): String {
    val root = JSONObject().put("suna", 1)
    val indexed = dao.library().first().filter(allowed::allows).associateBy(Media::uri)
    val media = JSONArray()
    val personal = dao.marks().first().associateBy(Mark::uri)
    val captions = dao.sidecars().associateBy(Sidecar::uri)
    val bookmarks = dao.bookmarks().first().groupBy(Bookmark::uri)
    val members = dao.entries().first().groupBy(Entry::mix)
    val playlistUris = members.values.flatten().mapTo(hashSetOf(), Entry::uri)
    for ((id, file) in indexed) {
        val mark = personal[id]
        if (mark == null && id !in captions && id !in bookmarks && id !in playlistUris) continue
        val obj = file.identity()
        if (mark != null) obj.put("mark", JSONObject().put("favorite", mark.favorite)
            .put("musicVideo", mark.musicVideo).put("hidden", mark.hidden).put("plays", mark.plays)
            .put("last", mark.lastPlayed).put("title", mark.title).put("artist", mark.artist).put("album", mark.album))
        obj.put("lyrics", captions[id]?.lyrics)
        obj.put("bookmarks", JSONArray(bookmarks[id].orEmpty().map { it.position }))
        media.put(obj)
    }
    val playlists = JSONArray()
    dao.mixes().first().forEach { mix ->
        playlists.put(JSONObject().put("name", mix.name).put("items",
            JSONArray(members[mix.id].orEmpty().map(Entry::uri).filter(indexed::containsKey))))
    }
    return root.put("media", media).put("playlists", playlists).toString()
}

data class RestoreResult(val media: Int, val missing: Int, val playlists: Int)

suspend fun Catalog.restore(data: String): RestoreResult {
    val json = JSONObject(data)
    require(json.getInt("suna") == 1)
    val media = json.getJSONArray("media").objects()
    val mixes = json.getJSONArray("playlists").objects()
    val allowed = currentGrants()
    return db.withTransaction {
        val local = dao.library().first().filter(allowed::allows)
        val byId = local.associateBy(Media::uri)
        val byPath = local.groupBy { Triple(it.folder, it.file, it.size) }
        val resolved = hashMapOf<String, String>()
        for (row in media) {
            val old = row.getString("uri")
            val file = row.getString("file")
            val size = row.getLong("bytes")
            val match = byId[old]?.takeIf { it.file == file && it.size == size } ?:
                byPath[Triple(row.getString("folder"), file, size)]?.singleOrNull() ?: continue
            val id = match.uri
            resolved[old] = id
            row.optJSONObject("mark")?.let { m ->
                dao.save(Mark(id, m.getBoolean("favorite"),
                    if (m.isNull("musicVideo")) null else m.getBoolean("musicVideo"),
                    m.optional("title"), m.optional("artist"), m.optional("album"), m.getBoolean("hidden"),
                    m.getLong("last").coerceIn(0, System.currentTimeMillis()), m.getInt("plays").coerceIn(0, 100000000)))
            }
            if (!row.isNull("lyrics")) dao.save(Sidecar(id, row.getString("lyrics").take(524288)))
            val times = row.getJSONArray("bookmarks")
            for (i in 0 until times.length()) {
                val at = times.getLong(i).coerceAtLeast(0)
                dao.save(Bookmark(id, at, com.suna.player.domain.formatTime(at)))
            }
        }
        for (obj in mixes) {
            val mix = Mix(UUID.randomUUID().toString(), obj.getString("name").take(120))
            require(mix.name.isNotBlank())
            dao.save(mix)
            dao.add(mix.id, obj.getJSONArray("items").strings().mapNotNull { resolved[it] })
        }
        RestoreResult(resolved.size, media.size - resolved.size, mixes.size)
    }
}
