package com.suna.player.data

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Describe the encoded recording, without inferring precision from the decoder's output. */
internal fun StreamInfo.audioDetails(): List<String> = buildList {
    if (bitDepth > 0) add("$bitDepth-bit")
    if (rate > 0) add((rate / 1000f).toString().removeSuffix(".0") + " kHz")
    when (channels) {
        1 -> add("Mono")
        2 -> add("Stereo")
        in 3..Int.MAX_VALUE -> add("$channels channels")
    }
    if (bitrate >= 1000 && bitDepth == 0) add((bitrate / 1000).toString() + " kbps")
}

private val pcmGuid = byteArrayOf(1, 0, 0, 0, 0, 0, 16, 0, -128, 0, 0, -86, 0, 56, -101, 113)

private fun InputStream.fillPrefix(bytes: ByteArray, start: Int = 0): Int {
    var size = start
    while (size < bytes.size) {
        val read = read(bytes, size, bytes.size - size)
        if (read <= 0) break
        size += read
    }
    return size
}

/** Parse a bounded file prefix only when the container agrees with Android's track metadata. */
internal fun StreamInfo.withSourceDepth(input: InputStream): StreamInfo {
    if (rate <= 0 || channels <= 0 || (mime != "audio/flac" && mime != "audio/raw")) return this
    // Android's FLAC extractor can expose decoded PCM as audio/raw. Identify the source
    // with its native marker and STREAMINFO, even when the extractor has already decoded it.
    val header = ByteArray(42)
    val size = input.fillPrefix(header)
    val prefix = ByteBuffer.wrap(header, 0, size)
    val flac = flacDepth(prefix)
    if (flac > 0) return copy(mime = "audio/flac", bitDepth = flac)
    if (mime != "audio/raw" || size < 12 || prefix.getInt(0) != 0x52494646 ||
        prefix.getInt(8) != 0x57415645) return this
    val wave = header.copyOf(64 * 1024)
    val end = if (size < header.size) size else input.fillPrefix(wave, size)
    val bits = waveDepth(ByteBuffer.wrap(wave, 0, end))
    return if (bits > 0) copy(bitDepth = bits) else this
}

private fun StreamInfo.flacDepth(data: ByteBuffer): Int {
    if (data.limit() < 42 || data.getInt(0) != 0x664c6143 || data.getInt(4) and Int.MAX_VALUE != 34) return 0
    val minBlock = data.getShort(8).toInt() and 0xffff
    val maxBlock = data.getShort(10).toInt() and 0xffff
    if (minBlock < 16 || minBlock > maxBlock) return 0
    val format = data.getInt(18)
    if (format ushr 12 != rate || (format ushr 9 and 7) + 1 != channels) return 0
    return ((format ushr 4 and 31) + 1).takeIf { it in 4..32 } ?: 0
}

private fun StreamInfo.waveDepth(data: ByteBuffer): Int {
    data.order(ByteOrder.LITTLE_ENDIAN)
    fun u16(offset: Int) = data.getShort(offset).toInt() and 0xffff
    var cursor = 12
    val end = minOf(data.limit().toLong(), (data.getInt(4).toLong() and 0xffffffffL) + 8).toInt()
    while (cursor <= end - 8) {
        val tag = data.getInt(cursor)
        val length = data.getInt(cursor + 4)
        cursor += 8
        if (length < 0 || length > end - cursor) return 0
        if (tag == 0x20746d66) { // fmt
            if (length < 16 || u16(cursor + 2) != channels || data.getInt(cursor + 4) != rate) return 0
            val width = u16(cursor + 14)
            val align = u16(cursor + 12)
            if (width !in 8..32 || width % 8 != 0 || align != channels * (width / 8) ||
                data.getInt(cursor + 8).toLong() != rate.toLong() * align) return 0
            return when (u16(cursor)) {
                1 -> width // integer PCM
                0xfffe -> { // WAVEFORMATEXTENSIBLE may pack e.g. 24 valid bits into 32.
                    if (length < 40 || u16(cursor + 16) !in 22..(length - 18) ||
                        pcmGuid.indices.any { data.get(cursor + 24 + it) != pcmGuid[it] }) return 0
                    u16(cursor + 18).takeIf { it in 1..width } ?: 0
                }
                else -> 0
            }
        }
        cursor += length + length % 2
    }
    return 0
}
