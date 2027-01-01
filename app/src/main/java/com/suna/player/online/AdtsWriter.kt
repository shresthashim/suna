package com.suna.player.online

import java.io.OutputStream
import kotlin.math.abs

private val sampleRates = intArrayOf(96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050,
    16000, 12000, 11025, 8000, 7350)

/** Keep complete ADTS frames in order. Timed ID3 at segment boundaries belongs to HLS only. */
internal class AdtsWriter(private val output: OutputStream) {
    private var config = -1
    private var written = 0L
    private var samples = 0L

    fun append(data: ByteArray): Long {
        fun byte(index: Int) = data[index].toInt() and 255
        var start = 0
        if (data.size >= 10 && byte(0) == 73 && byte(1) == 68 && byte(2) == 51) {
            var length = 0
            for (i in 6..9) {
                if (byte(i) > 127) throw DownloadUnavailable()
                length = (length shl 7) or byte(i)
            }
            start = 10 + length
        }
        if (start >= data.size) throw DownloadUnavailable()
        var index = start
        var blocks = 0
        while (index < data.size) {
            if (data.size - index < 7 || byte(index) != 255 || byte(index + 1) and 0xf6 != 0xf0)
                throw DownloadUnavailable()
            val header = if (byte(index + 1) and 1 == 1) 7 else 9
            val code = (byte(index + 2) shl 2) or (byte(index + 3) shr 6)
            if (config < 0) config = code
            if (code != config || (byte(index + 2) shr 2) and 15 > 12) throw DownloadUnavailable()
            val size = ((byte(index + 3) and 3) shl 11) or (byte(index + 4) shl 3) or (byte(index + 5) shr 5)
            if (size <= header || index + size > data.size) throw DownloadUnavailable()
            blocks += 1 + (byte(index + 6) and 3)
            index += size
        }
        val amount = data.size - start
        if (written + amount > MAX_ORIGINAL) throw OriginalTooLarge()
        output.write(data, start, amount)
        samples += blocks * 1024L
        written += amount
        return written
    }

    /** A truncated segment can end on a valid frame boundary. Check the complete VOD before publishing. */
    fun finish(durationMs: Long) {
        if (samples == 0L || durationMs <= 0) throw DownloadUnavailable()
        val rate = sampleRates[(config shr 4) and 15]
        val actualMs = samples * 1000 / rate
        if (abs(actualMs - durationMs) > 500) throw DownloadUnavailable()
    }
}
