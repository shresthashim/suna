package com.suna.player.data

import com.suna.player.domain.searchable

private const val MAX_ROWS = 20_000

internal data class ImportLine(val label: String, val options: List<Item>, val remote: Boolean = false)
internal enum class ImportStatus { Ready, Missing, Ambiguous, Duplicate, Skipped, External }
internal data class ImportResult(val line: ImportLine, val item: Item?, val status: ImportStatus)
internal data class ImportSummary(val results: List<ImportResult>) {
    val ready = results.mapNotNull { row -> row.item?.takeIf { row.status == ImportStatus.Ready } }
    val counts = results.groupingBy { it.status }.eachCount()
}

internal class PlaylistImport(val name: String, val lines: List<ImportLine>) {
    /** Keep the first occurrence in file order. Re-evaluate access before creating the playlist. */
    fun resolve(choices: Map<Int, String>, byId: Map<String, Item>): ImportSummary {
        val seen = hashSetOf<String>()
        return ImportSummary(lines.mapIndexed { index, line ->
            val choice = choices[index]
            val id = choice ?: line.options.singleOrNull()?.uri
            val selected = byId[id]?.takeUnless { it.online }
            val status = when {
                line.remote -> ImportStatus.External
                choice == "" -> ImportStatus.Skipped
                id == null && line.options.size > 1 -> ImportStatus.Ambiguous
                selected == null -> ImportStatus.Missing
                !seen.add(selected.uri) -> ImportStatus.Duplicate
                else -> ImportStatus.Ready
            }
            ImportResult(line, selected, status)
        })
    }
}

internal fun reviewPlaylist(name: String, text: String, items: List<Item>): PlaylistImport {
    val filename = name.substringBeforeLast('.').trim().take(120).ifEmpty { "Imported" }
    val available = items.filterNot(Item::online)
    val content = text.removePrefix("\uFEFF")
    val rows = if (name.substringAfterLast('.').lowercase() in listOf("csv", "tsv")) {
        table(content, available)
    } else paths(content, available)
    return PlaylistImport(filename, rows)
}

private fun paths(text: String, items: List<Item>): List<ImportLine> {
    val ids = items.associateBy(Item::uri)
    val folders = items.groupBy { (it.media.folder.trim('/') + "/" + it.media.file).trimStart('/').lowercase() }
    val names = items.groupBy { it.media.file.lowercase() }
    val scheme = Regex("^[A-Za-z][A-Za-z0-9+.\\-]+:")
    return buildList {
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isBlank() || line.startsWith('#')) continue
            require(size < MAX_ROWS)
            when {
                line.startsWith("content://") -> {
                    val item = ids[line]
                    add(ImportLine(item?.media?.file ?: "Unavailable device file", listOfNotNull(item)))
                }
                scheme.containsMatchIn(line) && !line.startsWith("file://") ->
                    add(ImportLine("External link", emptyList(), remote = true))
                else -> {
                    val path = line.replace('\\', '/').removePrefix("file://").removePrefix("/storage/emulated/0/")
                        .removePrefix("./").trimStart('/')
                    val file = path.substringAfterLast('/')
                    val options = folders[path.lowercase()] ?: names[file.lowercase()].orEmpty()
                    add(ImportLine(file.take(160), options))
                }
            }
        }
    }
}

/** Read standard quoted CSV/TSV fields including escaped quotes and line breaks. Ignore identifiers and URLs. */
private fun table(text: String, items: List<Item>): List<ImportLine> {
    val first = text.lineSequence().first()
    val delimiter = listOf(',', '\t', ';').maxBy { separator -> first.count { it == separator } }
    val rows = fields(text, delimiter).iterator()
    val header = rows.next().map(::searchable)
    val title = header.indexOfFirst { it in setOf("title", "track", "track name", "song name", "name") }
    val artist = header.indexOfFirst { it in setOf("artist", "artists", "artist name", "artist names", "artist name s", "track artist") }
    require(title >= 0 && artist >= 0)
    val labels = items.groupBy { searchable(it.title) to searchable(it.artist) }
    return buildList {
        while (rows.hasNext()) {
            val row = rows.next()
            val song = row.getOrNull(title).orEmpty().trim()
            val by = row.getOrNull(artist).orEmpty().trim()
            if (song.isBlank() && by.isBlank()) continue
            require(size < MAX_ROWS)
            val key = searchable(song) to searchable(by)
            val options = if (key.first.isBlank() || key.second.isBlank()) emptyList() else labels[key].orEmpty()
            add(ImportLine((song + " · " + by).replace('\n', ' ').take(160), options))
        }
    }
}

private fun fields(text: String, delimiter: Char): Sequence<List<String>> = sequence {
    val field = StringBuilder()
    val row = arrayListOf<String>()
    var quoted = false
    var i = 0
    while (i < text.length) {
        val c = text[i++]
        when {
            quoted && c == '"' && text.getOrNull(i) == '"' -> { field.append('"'); i++ }
            c == '"' -> quoted = !quoted
            quoted -> field.append(c)
            c == delimiter || c == '\r' || c == '\n' -> {
                require(row.size < 128)
                row += field.toString()
                field.setLength(0)
                if (c != delimiter) {
                    if (c == '\r' && text.getOrNull(i) == '\n') i++
                    yield(row.toList())
                    row.clear()
                }
            }
            else -> field.append(c)
        }
    }
    require(!quoted)
    if (field.isNotEmpty() || row.isNotEmpty()) yield(row + field.toString())
}

/** Imports resolve only to accessible device recordings, never to a remote address. */
fun parsePlaylist(text: String, items: List<Item>): List<Item> =
    reviewPlaylist("Imported.m3u", text, items).resolve(emptyMap(), items.associateBy(Item::uri)).ready

fun m3u(items: List<Item>) = buildString {
    appendLine("#EXTM3U")
    for (item in items) {
        if (item.online) continue
        appendLine("#EXTINF:" + (item.duration / 1000) + "," +
            (item.artist + " - " + item.title).replace('\n',' ').replace('\r',' '))
        val path = item.media.folder.trim('/') + "/" + item.media.file
        appendLine(path.replace('\n',' ').replace('\r',' '))
    }
}
