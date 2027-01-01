package com.suna.player.online

import com.suna.player.data.StreamResult
import java.io.BufferedInputStream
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

internal fun originalExtension(name: String): String? {
    val suffix = name.substringAfterLast('.', "").lowercase()
    return OriginalType.entries.firstOrNull { it.extension == suffix }?.extension
}

internal fun downloadType(mime: String?, extension: String?): OriginalType? {
    val type = mime?.substringBefore(';')?.trim()?.lowercase()
    return if (type == "application/octet-stream") OriginalType.entries.find { it.extension == extension }
    else audioType(type)
}

/** Reject a mismatched container or a web error page before opening the destination. */
internal fun BufferedInputStream.checkContainer(type: OriginalType) {
    val bytes = ByteArray(16)
    mark(bytes.size)
    var count = 0
    while (count < bytes.size) {
        val read = read(bytes, count, bytes.size - count)
        if (read <= 0) throw DownloadUnavailable()
        count += read
    }
    reset()
    fun tag(text: String, offset: Int = 0) = text.indices.all { bytes[offset + it].toInt() == text[it].code }
    val header = bytes[1].toInt() and 0xff
    val sync = bytes[0].toInt() == -1 && header and 0xe0 == 0xe0
    val recognized = when (type) {
        OriginalType.Wave -> (tag("RIFF") || tag("RF64")) && tag("WAVE", 8)
        OriginalType.Flac -> tag("fLaC") && bytes[4].toInt() and 0x7f == 0 &&
            bytes[5].toInt() == 0 && bytes[6].toInt() == 0 && bytes[7].toInt() == 34
        OriginalType.Aiff -> tag("FORM") && (tag("AIFF", 8) || tag("AIFC", 8))
        OriginalType.M4a -> tag("ftyp", 4)
        OriginalType.Mp3 -> tag("ID3") || sync && header and 6 != 0 && header and 0x18 != 8
        OriginalType.Aac -> tag("ID3") || sync && header and 0x16 == 0x10
        OriginalType.Ogg, OriginalType.Opus -> tag("OggS")
    }
    if (!recognized) throw DownloadUnavailable()
}

internal data class DownloadFormat(val type: OriginalType, val bytes: Long, val bitrate: Int)

internal data class Original(
    val track: StreamResult, val type: OriginalType, val bytes: Long, val bitrate: Int = 0,
    val choices: List<DownloadFormat> = emptyList(),
    val parallel: Boolean = false,
) {
    // WebM and Ogg carry the same Opus packets but their headers and page sizes differ.
    val repackOpus get() = type == OriginalType.Opus && com.suna.player.data.youtubeId(track.item.uri) != null
    val canUseRanges get() = bytes in MIN_RANGE_BYTES..MAX_ORIGINAL &&
        (type == OriginalType.Opus || type == OriginalType.M4a) && com.suna.player.data.youtubeId(track.item.uri) != null

    fun choose(format: DownloadFormat): Original {
        require(format in choices)
        val selected = copy(type = format.type, bytes = format.bytes, bitrate = format.bitrate)
        return if (parallel && !selected.canUseRanges) selected.copy(parallel = false) else selected
    }

    val filename: String
        get() {
            val item = track.item
            // A provider can suggest a title, never a path or a file extension.
            val label = (item.artist + " - " + item.title)
                .replace(Regex("""[\p{Cc}\p{Cf}/\\:*?"<>|]"""), " ")
                .replace(Regex("\\s+"), " ").trim(' ', '.').take(60).trimEnd()
            return label.ifEmpty { "Suna song" } + "." + type.extension
        }
}

internal class DownloadUnavailable : IOException()
internal class OriginalTooLarge : IOException()

private suspend fun Audius.publicOriginal(uri: String): StreamResult =
    details(listOf(uri)).singleOrNull()?.takeIf { it.downloadable } ?: throw DownloadUnavailable()

private fun HttpsURLConnection.originalType(track: StreamResult): OriginalType {
    instanceFollowRedirects = true
    setRequestProperty("Accept-Encoding", "identity")
    if (responseCode != 200) throw CatalogError(responseCode)
    if (url.protocol != "https" || contentLengthLong == 0L) throw DownloadUnavailable()
    if (contentLengthLong > MAX_ORIGINAL) throw OriginalTooLarge()
    return downloadType(contentType, track.originalExtension) ?: throw DownloadUnavailable()
}

/** Offer only the artist's original-file endpoint. Never fall back to copying a playback stream. */
internal suspend fun Audius.inspectOriginal(uri: String): Original {
    val track = publicOriginal(uri)
    return http.request(downloadEndpoint(uri)) { conn, _ ->
        conn.requestMethod = "HEAD"
        Original(track, conn.originalType(track), conn.contentLengthLong)
    }
}

internal suspend fun Audius.saveOriginal(
    original: Original,
    destination: (write: (OutputStream) -> Unit) -> Unit,
    progress: (Long) -> Unit,
) {
    val uri = original.track.item.uri
    val current = publicOriginal(uri) // Recheck while the system picker was open.
    http.request(downloadEndpoint(uri)) { conn, active ->
        if (conn.originalType(current) != original.type) throw DownloadUnavailable()
        val total = conn.contentLengthLong
        if (original.bytes > 0 && total > 0 && original.bytes != total) throw DownloadUnavailable()
        conn.inputStream.buffered().use { input ->
            if (!active()) throw IOException()
            input.checkContainer(original.type)
            if (!active()) throw IOException()
            destination { output ->
                copyOriginal(input, output, if (total > 0) total else original.bytes, active, progress)
            }
        }
    }
}

/** Count the incoming bytes even when the output uses a different container. */
internal class AudioInput(
    private val input: InputStream,
    val expected: Long,
    private val active: () -> Boolean,
    private val progress: (Long) -> Unit,
) {
    private var done = 0L
    private var lastUpdate = 0L

    init {
        if (expected > MAX_ORIGINAL) throw OriginalTooLarge()
    }

    fun read(buffer: ByteArray, start: Int, length: Int): Int {
        if (!active()) throw IOException()
        val count = input.read(buffer, start, length)
        if (count < 0) return count
        if (done + count > MAX_ORIGINAL) throw OriginalTooLarge()
        if (!active() || (expected > 0 && done + count > expected)) throw IOException()
        done += count
        val now = System.nanoTime()
        if (lastUpdate == 0L || now - lastUpdate >= 160_000_000L) {
            progress(done)
            lastUpdate = now
        }
        return count
    }

    fun finish() {
        if (!active() || done == 0L || (expected > 0 && done != expected)) throw IOException()
        progress(done)
    }
}

internal fun copyOriginal(
    input: InputStream, output: OutputStream, expected: Long, active: () -> Boolean,
    progress: (Long) -> Unit,
) {
    val source = AudioInput(input, expected, active, progress)
    val buffer = ByteArray(32 * 1024)
    while (true) {
        val count = source.read(buffer, 0, buffer.size)
        if (count < 0) break
        output.write(buffer, 0, count)
    }
    source.finish()
    output.flush()
}
