package com.suna.player.online

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.container.OpusUtil
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.random.Random

/**
 * Android treats .webm as video on some devices. Store the unchanged Opus packets in an
 * audio-only Ogg stream, with up to one second per page. See RFC 7845 sections 3–5.
 */
@OptIn(UnstableApi::class)
internal class OpusFile(
    private val output: OutputStream,
    head: ByteArray,
    title: String,
    artist: String,
) {
    private val serial = Random.nextInt()
    private val page = ByteBuffer.allocate(27 + 255 + 255 * 255).order(ByteOrder.LITTLE_ENDIAN)
    private val body = ByteArray(255 * 255)
    private val lacing = ByteArray(255)
    private var segments = 0
    private var bytes = 0
    private var pages = 0
    private var written = 0L
    private var samples = 0L
    private var previous = 0L
    private var trimmed = false
    private val preSkip: Int

    init {
        if (head.size !in 19..512 || !head.copyOfRange(0, 8).contentEquals("OpusHead".toByteArray()) ||
            OpusUtil.getChannelCount(head) !in 1..2) throw DownloadUnavailable()
        preSkip = OpusUtil.getPreSkipSamples(head)
        append(head, 0, head.size)
        flush(2) // Beginning of stream
        val tags = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
        fun tag(label: String) {
            val text = label.toByteArray()
            tags.putInt(text.size).put(text)
        }
        tags.put("OpusTags".toByteArray())
        tag("Suna")
        tags.putInt(2)
        tag("TITLE=" + title.take(200))
        tag("ARTIST=" + artist.take(200))
        append(tags.array(), 0, tags.position())
        flush(0)
    }

    fun packet(data: ByteArray, start: Int, size: Int, discardNs: Long) {
        if (size !in 1..61440 || trimmed || discardNs !in 0..120_000_000L) throw DownloadUnavailable()
        val count = OpusUtil.parsePacketAudioSampleCount(ByteBuffer.wrap(data, start, size).slice())
        val trim = (discardNs * 48_000 + 500_000_000) / 1_000_000_000
        if (count !in 120..5760 || trim > count) throw DownloadUnavailable()
        if (segments + size / 255 + 1 > 255 || samples - previous >= 48_000) flush(0)
        append(data, start, size)
        samples += count - trim
        trimmed = trim > 0
    }

    fun finish(durationMs: Long) {
        if (segments == 0 || samples <= preSkip || abs((samples - preSkip) / 48 - durationMs) > 3000)
            throw DownloadUnavailable()
        flush(4) // End of stream
    }

    private fun append(data: ByteArray, start: Int, size: Int) {
        data.copyInto(body, bytes, start, start + size)
        bytes += size
        repeat(size / 255) { lacing[segments++] = 0xff.toByte() }
        lacing[segments++] = (size % 255).toByte()
    }

    private fun flush(flags: Int) {
        page.clear()
        page.putInt(0x5367674f).put(0).put(flags.toByte()).putLong(samples)
        page.putInt(serial).putInt(pages++).putInt(0).put(segments.toByte())
        page.put(lacing, 0, segments).put(body, 0, bytes)
        val size = page.position()
        written += size
        if (written > MAX_ORIGINAL) throw OriginalTooLarge()
        page.putInt(22, Util.crc32(page.array(), 0, size, 0))
        output.write(page.array(), 0, size)
        previous = samples
        segments = 0
        bytes = 0
    }
}
