package com.suna.player.online

import com.suna.player.data.videoIdPattern
import java.io.IOException
import java.net.URI
import kotlin.math.roundToLong

internal enum class MusicIssue(val explanation: String) {
    Recording("This song isn’t available to stream."),
    SignIn("YouTube needs sign-in. Open the song in YouTube Music or try Audius."),
    Service("YouTube playback is unavailable right now. Try again later or use Audius."),
}

internal class UnavailableMusic(val issue: MusicIssue = MusicIssue.Recording) : IOException(issue.explanation)

internal fun checkPlayability(status: String?) {
    when (status) {
        "OK" -> Unit
        "LOGIN_REQUIRED", "AGE_CHECK_REQUIRED", "CONTENT_CHECK_REQUIRED" -> throw UnavailableMusic(MusicIssue.SignIn)
        "UNPLAYABLE", "LIVE_STREAM_OFFLINE" -> throw UnavailableMusic()
        else -> throw UnavailableMusic(MusicIssue.Service)
    }
}

internal data class Segment(val id: String, val index: Int)
internal class AudioPlaylist(val text: ByteArray, val segments: List<String>, val durationMs: Long)
private val segmentKey = Regex("""sunapart://music/([a-zA-Z0-9_-]{11})/(\d{1,5})\.aac""")
private val uriAttribute = Regex("(?:^|[:,])URI=\"([^\"]+)\"")
private val durationLine = Regex("""#EXTINF:([0-9]+(?:\.[0-9]+)?),.*""")

internal fun segmentFrom(uri: String): Segment? = segmentKey.matchEntire(uri)?.let {
    Segment(it.groupValues[1], it.groupValues[2].toInt())
}

/** Resolve public media URLs only in memory. Never forward playlist-supplied keys or arbitrary hosts. */
internal fun mediaAddress(value: String, playlist: Boolean): String {
    return validateAddress(value, playlist, direct = false)
}

internal fun directAudioAddress(value: String): String =
    validateAddress(value, playlist = false, direct = true)

private fun validateAddress(value: String, playlist: Boolean, direct: Boolean): String {
    if (value.length !in 32..8192) throw UnavailableMusic()
    val url = try { URI(value) } catch (_: Exception) { throw UnavailableMusic() }
    val host = url.host?.lowercase() ?: throw UnavailableMusic()
    if (url.scheme != "https" || url.port != -1 || url.rawUserInfo != null || url.rawFragment != null ||
        url.rawPath.contains("..") || url.rawPath.contains("%2e", true)) {
        throw UnavailableMusic()
    }
    val valid = when {
        playlist -> host == "manifest.googlevideo.com" && url.rawPath.startsWith("/api/manifest/hls_")
        !host.endsWith(".googlevideo.com") -> false
        direct -> url.rawPath == "/videoplayback" && !url.rawQuery.isNullOrBlank()
        else -> url.rawPath.startsWith("/videoplayback/")
    }
    if (!valid) throw UnavailableMusic()
    return value
}

internal fun audioVariant(text: String): String {
    if (!text.startsWith("#EXTM3U") || text.contains("#EXT-X-SESSION-KEY")) throw UnavailableMusic()
    val variants = text.lineSequence().filter {
        it.startsWith("#EXT-X-MEDIA:") && it.contains("TYPE=AUDIO") && it.contains("DEFAULT=YES")
    }.take(16).toList()
    // Prefer the full-rate default audio rendition over the low-bandwidth option.
    val line = variants.firstOrNull { it.contains("GROUP-ID=\"234\"") }
        ?: variants.lastOrNull() ?: throw UnavailableMusic()
    return mediaAddress(uriAttribute.find(line)?.groupValues?.get(1) ?: throw UnavailableMusic(), true)
}

/** Only finite, unencrypted audio. Media3 sees stable segment IDs even if a CDN URL expires. */
internal fun audioPlaylist(id: String, body: String, expectedSeconds: Long): AudioPlaylist {
    require(videoIdPattern.matches(id))
    if (!body.startsWith("#EXTM3U") || !body.trimEnd().endsWith("#EXT-X-ENDLIST")) throw UnavailableMusic()
    val urls = ArrayList<String>()
    val output = StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-PLAYLIST-TYPE:VOD\n")
    var target = 0
    var length = 0.0
    var pending = 0.0
    for (raw in body.lineSequence()) {
        val line = raw.trim()
        when {
            line.isEmpty() || line == "#EXTM3U" || line.startsWith("#EXT-X-VERSION:") ||
                line == "#EXT-X-PLAYLIST-TYPE:VOD" || line == "#EXT-X-ENDLIST" -> Unit
            line.startsWith("#EXT-X-TARGETDURATION:") -> {
                if (target != 0) throw UnavailableMusic()
                target = line.substringAfter(':').toIntOrNull()?.takeIf { it in 1..60 } ?: throw UnavailableMusic()
                output.appendLine(line)
            }
            line.startsWith("#EXTINF:") -> {
                val seconds = durationLine.matchEntire(line)?.groupValues?.get(1)?.toDoubleOrNull()
                    ?: throw UnavailableMusic()
                if (seconds <= 0 || seconds > target + 1 || pending != 0.0) throw UnavailableMusic()
                pending = seconds
            }
            line == "#EXT-X-DISCONTINUITY" -> output.appendLine(line)
            else -> {
                if (pending == 0.0 || target == 0 || urls.size >= 2500) throw UnavailableMusic()
                output.append("#EXTINF:").append(pending).appendLine(",")
                output.append("sunapart://music/").append(id).append('/').append(urls.size).appendLine(".aac")
                urls.add(mediaAddress(line, false))
                length += pending
                pending = 0.0
            }
        }
    }
    if (urls.isEmpty() || pending != 0.0 || expectedSeconds <= 0 ||
        kotlin.math.abs(length - expectedSeconds) > 3) throw UnavailableMusic()
    return AudioPlaylist(output.appendLine("#EXT-X-ENDLIST").toString().toByteArray(), urls, (length * 1000).roundToLong())
}
