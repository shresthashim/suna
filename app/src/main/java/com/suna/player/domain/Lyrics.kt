package com.suna.player.domain

data class Lyric(val atMs: Long?, val text: String)
private val stamp = Regex("""\[(\d{1,4}):([0-5]\d)(?:[.:](\d{1,3}))?]""")
private val offset = Regex("""\[offset:([+-]?\d{1,8})]""", RegexOption.IGNORE_CASE)
private val tag = Regex("""^\[[a-zA-Z]+:.*]$""")

fun parseLyrics(raw: String): List<Lyric> {
    val shift = offset.find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    return buildList {
        for (line in raw.lineSequence()) {
            val words = line.removePrefix("\uFEFF").replace(stamp, "").trim()
            if (words.isEmpty() || tag.matches(words)) continue
            if (!stamp.containsMatchIn(line)) add(Lyric(null, words))
            for (match in stamp.findAll(line)) {
                val (m, s, fraction) = match.destructured
                val time = m.toLong() * 60_000 + s.toLong() * 1000 + fraction.padEnd(3, '0').toLong()
                add(Lyric((time + shift).coerceAtLeast(0), words))
            }
        }
    }.sortedBy { it.atMs ?: Long.MAX_VALUE }
}

/** Last lyric that has started. Untimed text is deliberately never highlighted. */
fun List<Lyric>.activeLyric(position: Long): Int {
    var low = 0
    var high = size
    while (low < high) {
        val middle = (low + high) ushr 1
        if ((this[middle].atMs ?: Long.MAX_VALUE) <= position) low = middle + 1 else high = middle
    }
    return low - 1
}
