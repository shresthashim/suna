package com.suna.player.data

// A portable drive can come back with new MediaStore IDs and DATE_ADDED values.
// Keep the original drive in the key (source on API 29+, folder on older versions).
private data class CardFile(
    val source: String,
    val folder: String,
    val file: String,
    val video: Boolean,
    val size: Long,
    val modified: Long,
    val duration: Long,
)

private fun Media.cardFile(): CardFile? {
    if (!onCard() || file.isBlank() || size <= 0 || modified <= 0 || duration <= 0) return null
    return CardFile(source, folder, file, video, size, modified, duration)
}

/** Only relink a unique offline reference to a unique, unclaimed current row. */
internal fun cardReconnections(saved: List<Media>, current: List<Media>): Map<String, String> {
    val claimed = saved.mapTo(hashSetOf(), Media::uri)
    val missing = saved.filterNot(Media::available).groupBy { it.cardFile() }
    val matches = mutableMapOf<CardFile, String?>()
    for (row in current) {
        val key = row.cardFile() ?: continue
        if (key !in missing) continue
        matches[key] = if (key in matches || row.uri in claimed) null else row.uri
    }
    return buildMap {
        for ((key, uri) in matches) {
            val old = missing[key]?.singleOrNull() ?: continue
            if (uri != null) put(old.uri, uri)
        }
    }
}
