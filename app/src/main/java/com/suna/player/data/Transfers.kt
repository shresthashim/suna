package com.suna.player.data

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
        if (item.online) continue
        appendLine("#EXTINF:" + (item.duration / 1000) + "," +
            (item.artist + " - " + item.title).replace('\n',' ').replace('\r',' '))
        val path = item.media.folder.trim('/') + "/" + item.media.file
        appendLine(path.replace('\n',' ').replace('\r',' '))
    }
}
