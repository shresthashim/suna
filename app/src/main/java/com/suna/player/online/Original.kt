package com.suna.player.online

import com.suna.player.data.StreamResult
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.net.ssl.HttpsURLConnection

internal const val MAX_ORIGINAL = 256L * 1024 * 1024

internal enum class OriginalType(val extension: String, val mime: String) {
    Wave("wav", "audio/x-wav"), Flac("flac", "audio/flac"), Mp3("mp3", "audio/mpeg"),
    Aiff("aiff", "audio/aiff"), M4a("m4a", "audio/mp4"), Aac("aac", "audio/aac"),
    Ogg("ogg", "audio/ogg"), Opus("opus", "audio/opus"),
}

internal fun audioType(mime: String?): OriginalType? = when (mime?.substringBefore(';')?.trim()?.lowercase()) {
    "audio/wav", "audio/wave", "audio/x-wav", "audio/vnd.wave" -> OriginalType.Wave
    "audio/x-flac", "audio/flac" -> OriginalType.Flac
    "audio/mpeg", "audio/mp3" -> OriginalType.Mp3
    "audio/x-aiff", "audio/aiff" -> OriginalType.Aiff
    "audio/mp4", "audio/m4a", "audio/x-m4a" -> OriginalType.M4a
    "audio/aac" -> OriginalType.Aac
    "audio/ogg" -> OriginalType.Ogg
    "audio/opus" -> OriginalType.Opus
    else -> null
}

internal data class Original(val track: StreamResult, val type: OriginalType, val bytes: Long) {
    val filename: String
        get() {
            val item = track.item
            // A provider can suggest a title, never a path or a file extension.
            val label = (item.artist + " - " + item.title)
                .replace(Regex("""[\p{Cc}\p{Cf}/\\:*?"<>|]"""), " ")
                .replace(Regex("\\s+"), " ").trim(' ', '.').take(60).trimEnd()
            return label.ifEmpty { "Audius song" } + "." + type.extension
        }
}

internal class DownloadUnavailable : IOException()
internal class OriginalTooLarge : IOException()

private suspend fun Audius.publicOriginal(uri: String): StreamResult =
    details(listOf(uri)).singleOrNull()?.takeIf { it.downloadable } ?: throw DownloadUnavailable()

private fun HttpsURLConnection.originalType(): OriginalType {
    instanceFollowRedirects = true
    setRequestProperty("Accept-Encoding", "identity")
    if (responseCode != 200) throw CatalogError(responseCode)
    if (url.protocol != "https" || contentLengthLong == 0L) throw DownloadUnavailable()
    if (contentLengthLong > MAX_ORIGINAL) throw OriginalTooLarge()
    return audioType(contentType) ?: throw DownloadUnavailable()
}

/** Offer only the artist's original-file endpoint. Never fall back to copying a playback stream. */
internal suspend fun Audius.inspectOriginal(uri: String): Original {
    val track = publicOriginal(uri)
    return http.request(downloadEndpoint(uri)) { conn, _ ->
        conn.requestMethod = "HEAD"
        Original(track, conn.originalType(), conn.contentLengthLong)
    }
}

internal suspend fun Audius.saveOriginal(
    original: Original,
    destination: (write: (OutputStream) -> Unit) -> Unit,
    progress: (Long) -> Unit,
) {
    val uri = original.track.item.uri
    publicOriginal(uri) // Access may have changed while the system picker was open.
    http.request(downloadEndpoint(uri)) { conn, active ->
        if (conn.originalType() != original.type) throw DownloadUnavailable()
        val total = conn.contentLengthLong
        if (original.bytes > 0 && total > 0 && original.bytes != total) throw DownloadUnavailable()
        conn.inputStream.use { input ->
            if (!active()) throw IOException()
            destination { output ->
                copyOriginal(input, output, if (total > 0) total else original.bytes, active, progress)
            }
        }
    }
}

internal fun copyOriginal(
    input: InputStream, output: OutputStream, expected: Long, active: () -> Boolean,
    progress: (Long) -> Unit,
) {
    if (expected > MAX_ORIGINAL) throw OriginalTooLarge()
    val buffer = ByteArray(32 * 1024)
    var done = 0L
    var next = 0L
    while (active()) {
        val count = input.read(buffer)
        if (count < 0) break
        if (done + count > MAX_ORIGINAL) throw OriginalTooLarge()
        if (!active() || (expected > 0 && done + count > expected)) throw IOException()
        output.write(buffer, 0, count)
        done += count
        if (done >= next) {
            progress(done)
            next = done + 256 * 1024
        }
    }
    if (!active() || done == 0L || (expected > 0 && done != expected)) throw IOException()
    output.flush()
    progress(done)
}
