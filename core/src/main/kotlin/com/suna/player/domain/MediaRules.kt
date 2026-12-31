package com.suna.player.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

private val musicPattern = Regex(
    """\b(music[ _-]?videos?|official[ _-]?(music[ _-]?)?(video|audio)|lyrics?|vevo|live[ _-]?session|mv|acoustic|concert|karaoke)\b""",
    RegexOption.IGNORE_CASE
)

fun likelyMusicVideo(file: String, folder: String, durationMs: Long, artist: String): Boolean {
    val text = (folder + " " + file.substringBeforeLast('.')).replace('_', ' ')
    if (musicPattern.containsMatchIn(text) || "संगीत" in text) return true
    if (durationMs !in 60_000L..900_000L) return false
    return folder.split('/').any { it.equals("music", true) } ||
        (artist.isNotBlank() && artist != "<unknown>" && " - " in file)
}

fun isHidden(folder: String, name: String) =
    name.startsWith('.') || folder.split('/').any { it.startsWith('.') && it.length > 1 }

fun formatTime(positionMs: Long): String {
    val seconds = positionMs.coerceAtLeast(0) / 1000
    val short = (seconds / 60 % 60).toString() + ":" + (seconds % 60).toString().padStart(2, '0')
    return if (seconds < 3600) short else (seconds / 3600).toString() + ":" + short.padStart(5, '0')
}

fun fileSize(bytes: Long): String = when {
    bytes <= 0 -> "Unknown size"
    bytes >= 1_000_000_000 -> String.format(Locale.ROOT, "%.2f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format(Locale.ROOT, "%.1f MB", bytes / 1e6)
    else -> String.format(Locale.ROOT, "%.1f KB", bytes / 1e3)
}

/** Normalize once per item. Preserve combining marks in e.g. Devanagari while folding Latin accents. */
fun searchable(value: String): String {
    val lower = value.lowercase(Locale.ROOT)
    val text = if (lower.all { it.code < 128 }) lower else Normalizer.normalize(lower, Normalizer.Form.NFD)
    return buildString(text.length) {
        var offset = 0
        var separator = false
        while (offset < text.length) {
            val cp = text.codePointAt(offset)
            offset += Character.charCount(cp)
            if (cp in 0x0300..0x036f) continue
            val word = if (cp < 128) cp in 'a'.code..'z'.code || cp in '0'.code..'9'.code else
                Character.isLetterOrDigit(cp) || when (Character.getType(cp).toByte()) {
                    Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK, Character.NON_SPACING_MARK,
                    Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
                    else -> false
                }
            if (word) {
                if (separator) append(' ')
                appendCodePoint(cp)
                separator = false
            } else separator = isNotEmpty()
        }
    }
}

/** One insertion, deletion, substitution, or adjacent transposition in a word slice. */
internal fun near(a: String, b: String, start: Int = 0, end: Int = b.length): Boolean {
    val length = end - start
    val shorter = minOf(a.length, length)
    if (shorter < 4 || kotlin.math.abs(length - a.length) > 1) return false
    var i = 0
    while (i < shorter && a[i] == b[start + i]) i++
    if (i == shorter) return true
    val j = start + i
    if (a.length < length) return a.regionMatches(i, b, j + 1, shorter - i)
    if (a.length > length) return a.regionMatches(i + 1, b, j, shorter - i)
    if (a.regionMatches(i + 1, b, j + 1, shorter - i - 1)) return true
    return i + 1 < shorter && a[i] == b[j + 1] && b[j] == a[i + 1] &&
        a.regionMatches(i + 2, b, j + 2, shorter - i - 2)
}

class Query(raw: String) {
    private val terms = searchable(raw).split(' ').filter(String::isNotEmpty).take(12)
    fun matches(normalized: String): Boolean = terms.all { term ->
        normalized.contains(term) || (term.length in 4..48 && similarWord(term, normalized))
    }

    private fun similarWord(term: String, text: String): Boolean {
        var start = 0
        while (start < text.length) {
            val space = text.indexOf(' ', start)
            val end = if (space == -1) text.length else space
            if (near(term, text, start, end)) return true
            start = end + 1
        }
        return false
    }
}

/** Spread artists into rounds and preserve the input multiset, including deliberate repeats. */
fun <T> smartShuffle(input: List<T>, random: Random = Random.Default, artist: (T) -> String): List<T> {
    val buckets = input.shuffled(random).groupBy(artist).mapValues { ArrayDeque(it.value) }.toMutableMap()
    val result = ArrayList<T>(input.size)
    while (buckets.isNotEmpty()) {
        val keys = buckets.keys.shuffled(random).toMutableList()
        if (keys.size > 1 && result.isNotEmpty() && keys.first() == artist(result.last())) {
            keys.add(keys.removeAt(0))
        }
        for (key in keys) {
            val tracks = buckets.getValue(key)
            result.add(tracks.removeFirst())
            if (tracks.isEmpty()) buckets.remove(key)
        }
    }
    return result
}

fun resumeAt(position: Long, duration: Long): Long =
    if (position < 1_000 || (duration > 0 && duration - position < 2_000)) 0 else position
