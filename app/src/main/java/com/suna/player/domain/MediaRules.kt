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

private val accents = Regex("[\\u0300-\\u036f]")
private val splitWords = Regex("[^\\p{L}\\p{M}\\p{N}]+")
fun searchable(value: String) =
    Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(accents, "").replace(splitWords, " ").trim()

/** One insertion, deletion, substitution, or adjacent transposition. */
internal fun near(a: String, b: String): Boolean {
    if (a.length > b.length) return near(b, a)
    if (b.length - a.length > 1 || a.length < 4) return false
    var i = 0
    while (i < a.length && a[i] == b[i]) i++
    if (i == a.length) return true
    if (a.length < b.length) return a.regionMatches(i, b, i + 1, a.length - i)
    if (a.regionMatches(i + 1, b, i + 1, a.length - i - 1)) return true
    return i + 1 < a.length && a[i] == b[i + 1] && b[i] == a[i + 1] &&
        a.regionMatches(i + 2, b, i + 2, a.length - i - 2)
}

class Query(raw: String) {
    private val terms = searchable(raw).split(' ').filter(String::isNotEmpty).take(12)
    fun matches(normalized: String): Boolean = terms.all { term ->
        normalized.contains(term) ||
            (term.length in 4..48 && normalized.splitToSequence(' ').any { near(term, it) })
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
