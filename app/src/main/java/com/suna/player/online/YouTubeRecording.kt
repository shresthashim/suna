package com.suna.player.online

import com.suna.player.data.*
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** These network addresses must never appear in a data class, a saved state or a log message. */
internal class AudioFile(val address: String, val format: DownloadFormat)

private fun List<AudioFile>.bestFormats(): List<AudioFile> =
    // Apply the limit before choosing a bitrate. Retain an oversized result when it is
    // the only option so the dialog can explain why this recording will not fit.
    sortedWith(compareBy<AudioFile> { it.format.bytes > MAX_ORIGINAL }.thenByDescending { it.format.bitrate })
        .distinctBy { it.format.type }
        .sortedByDescending { it.format.type == OriginalType.Opus && it.format.bitrate >= 96_000 }

internal class Recording(
    val track: StreamResult,
    val files: List<AudioFile>,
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

private fun JSONObject.file(type: OriginalType): AudioFile? {
    val address = try { directAudioAddress(optString("url")) } catch (_: UnavailableMusic) { return null }
    val size = optLong("contentLength", optLong("bytes", -1))
    if (size != -1L && size < 16) return null
    val bitrate = optInt("averageBitrate", optInt("bitrate")).takeIf { it in 1..2_000_000 } ?: 0
    return AudioFile(address, DownloadFormat(type, size, bitrate))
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
    val files = formats.filter { fmt ->
        val time = fmt.optLong("approxDurationMs", seconds * 1000)
        !fmt.has("drmFamilies") && !fmt.has("licenseInfos") && !fmt.optBoolean("isDrc") &&
            !fmt.has("width") && !fmt.has("height") &&
            fmt.optJSONObject("audioTrack")?.optBoolean("audioIsDefault", true) != false &&
            time in (seconds * 1000 - 3000)..(seconds * 1000 + 3000)
    }.mapNotNull {
        val mime = it.optString("mimeType")
        when {
            mime.startsWith("audio/mp4;") && mime.contains("mp4a.") -> it.file(OriginalType.M4a)
            mime.startsWith("audio/webm;") && mime.contains("opus") &&
                it.optInt("audioChannels", 2) in 1..2 -> it.file(OriginalType.Opus)
            else -> null
        }
    }.bestFormats()
    val manifest = streams.optString("hlsManifestUrl").takeIf(String::isNotEmpty)
    if (files.isEmpty() && manifest == null && formats.any { it.has("drmFamilies") || it.has("licenseInfos") })
        throw UnavailableMusic()
    return Recording(track, files, manifest, true, (streams.optLong("expiresInSeconds", 1800) - 90).coerceIn(0, 3600))
}

internal fun backupRecording(id: String, json: String): Recording {
    val response = JSONObject(json)
    val track = response.songLabel()?.takeIf { youtubeId(it.item.uri) == id } ?: throw UnavailableMusic()
    val choices = response.optJSONArray("formats").candidates()
    val files = choices.mapNotNull {
        when (it.optString("kind")) {
            "opus" -> it.file(OriginalType.Opus)
            "m4a" -> it.file(OriginalType.M4a)
            else -> null
        }
    }.bestFormats()
    val manifest = choices.filter { it.optString("kind") == "hls" }
        .maxWithOrNull(compareBy({ it.optBoolean("full") }, { it.optInt("bitrate") }))?.optString("url")
    return Recording(track, files, manifest, false, 300)
}

/** Retry a technical failure once. Explicit service decisions and cancellation are final. */
internal suspend fun <T : Any> withMusicFallback(primary: suspend () -> T, fallback: suspend () -> T?): T {
    try {
        return primary()
    } catch (error: Exception) {
        val retry = when (error) {
            is CatalogError -> error.status in 500..599
            is UnavailableMusic -> error.issue == MusicIssue.Service
            is SocketTimeoutException -> true
            is InterruptedIOException, is OriginalTooLarge, is DownloadUnavailable -> false
            is IOException, is JSONException -> true
            else -> false
        }
        if (!retry) throw error
        currentCoroutineContext().ensureActive()
        return fallback() ?: throw error
    }
}
