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

/** Parse a bounded file prefix only when the container agrees with Android's track metadata. */
internal fun StreamInfo.withSourceDepth(input: InputStream): StreamInfo {
    if (rate <= 0 || channels <= 0) return this
    val limit = when (mime) {
        "audio/flac" -> 42 // magic, metadata header and the 34-byte STREAMINFO block
        "audio/raw" -> 64 * 1024
        else -> return this
    }
    val bytes = ByteArray(limit)
    var size = 0
    while (size < limit) {
        val read = input.read(bytes, size, limit - size)
        if (read <= 0) break
        size += read
    }
    val prefix = ByteBuffer.wrap(bytes, 0, size)
    val bits = if (mime == "audio/flac") flacDepth(prefix) else waveDepth(prefix)
    return if (bits > 0) copy(bitDepth = bits) else this
}

private fun StreamInfo.flacDepth(data: ByteBuffer): Int {
    if (data.remaining() < 42 || data.int != 0x664c6143 || data.int and Int.MAX_VALUE != 34) return 0
    val format = data.getInt(18)
    if (format ushr 12 != rate || (format ushr 9 and 7) + 1 != channels) return 0
    return ((format ushr 4 and 31) + 1).takeIf { it in 4..32 } ?: 0
}

private fun StreamInfo.waveDepth(data: ByteBuffer): Int {
    if (data.remaining() < 12 || data.getInt(0) != 0x52494646 || data.getInt(8) != 0x57415645) return 0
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
