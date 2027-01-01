package com.suna.player.online

import com.suna.player.data.*
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** These network addresses must never appear in a data class, a saved state or a log message. */
internal class AudioFile(val address: String, val bytes: Long, val bitrate: Int)
internal class Recording(
    val track: StreamResult,
    val file: AudioFile?,
    val manifest: String?,
    val master: Boolean,
    val ttl: Long,
)

internal fun JSONObject.songLabel(): StreamResult? =
    youtubeResult(optString("id"), optString("title"), optString("artist"), "", optLong("seconds"), null)

internal fun backupSongs(json: String): OnlinePage? {
    val rows = JSONArray(json)
    val songs = (0 until minOf(rows.length(), RESULT_LIMIT)).mapNotNull {
        rows.optJSONObject(it)?.songLabel()
    }.distinctBy { it.item.uri }
    return if (songs.isEmpty()) null else OnlinePage(songs)
}

private fun JSONObject.file(): AudioFile? {
    val address = try { directAudioAddress(optString("url")) } catch (_: UnavailableMusic) { return null }
    val size = optLong("contentLength", optLong("bytes", -1))
    if (size != -1L && size < 16) return null
    val bitrate = optInt("averageBitrate", optInt("bitrate")).takeIf { it in 1..2_000_000 } ?: 0
    return AudioFile(address, size, bitrate)
}

private fun JSONArray?.candidates(): List<JSONObject> {
    if (this == null) return emptyList()
    return (0 until minOf(length(), 128)).mapNotNull { optJSONObject(it) }
}

internal fun playerRecording(id: String, response: JSONObject): Recording {
    checkPlayability(response.optJSONObject("playabilityStatus")?.optString("status"))
    val details = response.optJSONObject("videoDetails") ?: throw UnavailableMusic(MusicIssue.Service)
    if (details.optString("videoId") != id || details.optBoolean("isLive") || details.optBoolean("isPrivate") ||
        details.optBoolean("isUpcoming")) throw UnavailableMusic()
    val seconds = details.optLong("lengthSeconds")
    val track = youtubeResult(id, details.optString("title", "YouTube track"), details.optString("author"),
        "", seconds, details.optString("channelId").takeIf(channelId::matches)) ?: throw UnavailableMusic()
    val streams = response.optJSONObject("streamingData") ?: throw UnavailableMusic(MusicIssue.Service)
    if (streams.has("drmFamilies") || streams.has("licenseInfos")) throw UnavailableMusic()
    val formats = streams.optJSONArray("adaptiveFormats").candidates()
    val file = formats.filter { fmt ->
        val type = fmt.optString("mimeType")
        val time = fmt.optLong("approxDurationMs", seconds * 1000)
        type.startsWith("audio/mp4;") && type.contains("mp4a.") &&
            !fmt.has("drmFamilies") && !fmt.has("licenseInfos") && !fmt.optBoolean("isDrc") &&
            !fmt.has("width") && !fmt.has("height") &&
            fmt.optJSONObject("audioTrack")?.optBoolean("audioIsDefault", true) != false &&
            time in (seconds * 1000 - 3000)..(seconds * 1000 + 3000)
    }.mapNotNull { it.file() }.maxByOrNull { it.bitrate }
    val manifest = streams.optString("hlsManifestUrl").takeIf(String::isNotEmpty)
    if (file == null && manifest == null && formats.any { it.has("drmFamilies") || it.has("licenseInfos") })
        throw UnavailableMusic()
    return Recording(track, file, manifest, true, (streams.optLong("expiresInSeconds", 1800) - 90).coerceIn(0, 3600))
}

internal fun backupRecording(id: String, json: String): Recording {
    val response = JSONObject(json)
    val track = response.songLabel()?.takeIf { youtubeId(it.item.uri) == id } ?: throw UnavailableMusic()
    val choices = response.optJSONArray("formats").candidates()
    val file = choices.filter { it.optString("kind") == "m4a" }.mapNotNull { it.file() }.maxByOrNull { it.bitrate }
    val manifest = choices.filter { it.optString("kind") == "hls" }
        .maxWithOrNull(compareBy({ it.optBoolean("full") }, { it.optInt("bitrate") }))?.optString("url")
    return Recording(track, file, manifest, false, 300)
}

/** Retry a technical failure once. Explicit service decisions and cancellation are final. */
internal suspend fun <T : Any> withMusicFallback(primary: suspend () -> T, fallback: suspend () -> T?): T {
    try {
        return primary()
    } catch (error: Exception) {
        val retry = when (error) {
            is CatalogError -> error.status in 500..599
            is UnavailableMusic -> error.issue == MusicIssue.Service
            is InterruptedIOException, is OriginalTooLarge, is DownloadUnavailable -> false
            is IOException, is JSONException -> true
            else -> false
        }
        if (!retry) throw error
        currentCoroutineContext().ensureActive()
        return fallback() ?: throw error
    }
}
