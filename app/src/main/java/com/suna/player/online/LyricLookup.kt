package com.suna.player.online

import com.suna.player.data.Media
import com.suna.player.data.online
import com.suna.player.domain.searchable
import kotlinx.coroutines.*
import org.json.JSONArray
import java.net.URLEncoder
import kotlin.math.abs

internal data class ProviderLyrics(val uri: String, val text: String)

private val joiner = Regex("""\s*(?:,|&|\s(?:ft\.?|feat\.?|featuring|x)\s)\s*""", RegexOption.IGNORE_CASE)
private fun Media.mainArtist() = artist.split(joiner, 2).first().trim().ifBlank { artist }

internal fun lyricEndpoint(song: Media): String {
    // Use only the online recording label. Never serialize a local item or a personal spelling override.
    require(song.online && song.duration > 0 && song.title.isNotBlank() && song.artist.isNotBlank())
    fun String.encode() = URLEncoder.encode(take(160), "UTF-8")
    return "https://lrclib.net/api/search?track_name=" + song.title.encode() + "&artist_name=" + song.mainArtist().encode()
}

internal fun matchesRecording(song: Media, title: String, artist: String, duration: Double): Boolean {
    if (!song.online || song.duration <= 0 || !duration.isFinite() || duration <= 0) return false
    if (abs(duration * 1000 - song.duration) > 2500) return false
    if (searchable(song.title) != searchable(title)) return false
    val name = searchable(song.mainArtist())
    return name.isNotBlank() && (" " + searchable(artist) + " ").contains(" $name ")
}

internal fun matchingLyrics(song: Media, body: String): ProviderLyrics? {
    val rows = JSONArray(body)
    var best = Double.MAX_VALUE
    var result: ProviderLyrics? = null
    for (index in 0 until minOf(20, rows.length())) {
        val row = rows.optJSONObject(index) ?: continue
        val duration = row.optDouble("duration")
        if (row.optBoolean("instrumental") ||
            !matchesRecording(song, row.optString("trackName"), row.optString("artistName"), duration)) continue
        fun text(field: String) = if (row.isNull(field)) null else row.optString(field)
            .takeIf { it.isNotBlank() && it.length <= 131_072 && it.count { c -> c == '[' } < 4096 }
        val timed = text("syncedLyrics")
        val words = timed ?: text("plainLyrics") ?: continue
        val score = abs(duration * 1000 - song.duration) + if (timed == null) 3000 else 0
        if (score < best) {
            best = score
            result = ProviderLyrics(song.uri, words)
        }
    }
    return result
}

internal suspend fun Http.lookupLyrics(song: Media): ProviderLyrics? = withContext(Dispatchers.Default) {
    val bytes = read(lyricEndpoint(song), 1_500_000)
    ensureActive()
    matchingLyrics(song, bytes.toString(Charsets.UTF_8))
}
