package com.suna.player.playback

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoDecoderException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/** Media3's initialization fallback does not handle failure on the first input buffer. */
@OptIn(UnstableApi::class)
internal class VideoDecoders : MediaCodecSelector {
    // Media3 queries codecs on its playback thread. Failure and item change
    // callbacks run on the application looper. Never query Android codecs there.
    private val names = ConcurrentHashMap<String, Set<String>>()
    @Volatile private var failed: Pair<String, String>? = null

    override fun getDecoderInfos(mimeType: String, secure: Boolean, tunneling: Boolean): List<MediaCodecInfo> {
        val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunneling)
        if (secure || tunneling || !MimeTypes.isVideo(mimeType)) return all
        return select(mimeType, all) { it.name }
    }

    internal fun <T> select(mime: String, all: List<T>, name: (T) -> String): List<T> {
        val skip = failed
        if (skip != null && skip.first == mime) {
            val remaining = all.filterNot { name(it) == skip.second }
            return if (remaining.isEmpty()) all else Collections.unmodifiableList(remaining)
        }
        names[mime] = all.mapTo(mutableSetOf(), name)
        return all
    }

    fun retry(error: PlaybackException): Boolean {
        if (error.errorCode != PlaybackException.ERROR_CODE_DECODING_FAILED) return false
        val cause = error.cause as? MediaCodecVideoDecoderException ?: return false
        val codec = cause.codecInfo ?: return false
        if (codec.secure || !cause.isSurfaceValid) return false
        return exclude(codec.mimeType, codec.name)
    }

    internal fun exclude(mime: String, name: String): Boolean {
        val choices = names[mime] ?: return false
        if (failed != null || choices.size < 2 || name !in choices) return false
        failed = mime to name
        return true
    }

    fun nextItem() {
        // A bad file must not disable hardware acceleration for the next recording.
        failed = null
    }
}
