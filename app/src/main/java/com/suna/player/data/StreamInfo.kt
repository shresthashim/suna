package com.suna.player.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class StreamInfo(
    val mime: String,
    val rate: Int = 0,
    val channels: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 0,
    val bitrate: Int = 0,
    val durationMs: Long = 0L,
    val language: String? = null,
    val bitDepth: Int = 0,
) {
    val audio get() = mime.startsWith("audio/")
    val video get() = mime.startsWith("video/")
    val codec get() = when (mime) {
        "audio/mpeg" -> "MP3"
        "audio/mpeg-L2" -> "MP2"
        "audio/mp4a-latm", "audio/aac" -> "AAC"
        "audio/flac" -> "FLAC"
        "audio/alac" -> "ALAC"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/raw" -> "PCM"
        "video/avc" -> "H.264"
        "video/hevc" -> "H.265"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/av01" -> "AV1"
        "video/mp4v-es" -> "MPEG-4"
        "video/mpeg2" -> "MPEG-2"
        "text/3gpp", "text/3gpp-tt", "application/x-quicktime-tx3g" -> "Timed text"
        "text/vtt" -> "WebVTT"
        else -> mime
    }
}

private fun MediaFormat.streamInfo(): StreamInfo? {
    val mime = getString(MediaFormat.KEY_MIME) ?: return null
    if (!mime.startsWith("audio/") && !mime.startsWith("video/") &&
        !mime.startsWith("text/") && !mime.contains("tx3g")) return null
    fun number(key: String) = if (containsKey(key)) try {
        getInteger(key)
    } catch (_: ClassCastException) { 0 } else 0
    return StreamInfo(mime, number(MediaFormat.KEY_SAMPLE_RATE), number(MediaFormat.KEY_CHANNEL_COUNT),
        number(MediaFormat.KEY_WIDTH), number(MediaFormat.KEY_HEIGHT), number(MediaFormat.KEY_FRAME_RATE),
        number(MediaFormat.KEY_BIT_RATE), if (containsKey(MediaFormat.KEY_DURATION))
            getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0) / 1000 else 0L,
        getString(MediaFormat.KEY_LANGUAGE)?.takeIf { it.isNotBlank() && it != "und" })
}

private val inspection = Dispatchers.IO.limitedParallelism(2)

/** Read track headers on demand, without opening a player or requesting audio focus. */
internal suspend fun Context.inspectStreams(file: Media): List<StreamInfo> = withContext(inspection) {
    val uri = file.uri.toUri()
    if (uri.scheme != "content") return@withContext emptyList()
    try {
        val extractor = MediaExtractor()
        try {
            val descriptor = contentResolver.openAssetFileDescriptor(uri, "r") ?: return@withContext emptyList()
            descriptor.use { extractor.setDataSource(it) }
            val streams = (0 until extractor.trackCount.coerceAtMost(32)).mapNotNull { index ->
                ensureActive()
                extractor.getTrackFormat(index).streamInfo()
            }
            val audio = streams.singleOrNull { it.audio }
            if (audio == null || audio.mime != "audio/flac" && audio.mime != "audio/raw") return@withContext streams
            ensureActive()
            val inspected = try {
                contentResolver.openInputStream(uri)?.use(audio::withSourceDepth)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (inspected == null || inspected === audio) streams else streams.map { if (it === audio) inspected else it }
        } finally {
            extractor.release()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Some providers expose only a pipe or lose access while the details screen is open.
        emptyList()
    }
}
