package com.suna.player.playback

import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.abs

/**
 * The decoder thread owns the cursor. The UI samples a small envelope on its normal clock,
 * without a second decoder, a microphone, a disk recording or a frame-rate coroutine.
 */
internal class Waveform {
    private class Envelope(val id: String, val frames: Long) {
        val peaks = AtomicIntegerArray(BARS)
    }

    @Volatile var visible = false
    @Volatile private var current: Envelope? = null
    private var position = 0L
    private var stride = 0

    fun start(id: String?, offsetUs: Long, durationUs: Long, rate: Int, channels: Int) {
        if (id == null || durationUs !in 1..86_400_000_000L || rate !in 8000..192000 || channels !in 1..2) {
            current = null
            return
        }
        stride = channels * 2
        position = offsetUs.coerceIn(0, durationUs) * rate / 1_000_000
        val frames = (durationUs * rate / 1_000_000).coerceAtLeast(1)
        val old = current
        if (old?.id != id || old.frames != frames) current = Envelope(id, frames)
    }

    fun read(pcm: ByteBuffer) {
        val envelope = current ?: return
        val start = position
        val frames = pcm.remaining() / stride
        position += frames
        if (!visible || start >= envelope.frames) return
        // Sparse absolute reads leave Media3's buffer and its position untouched.
        var i = 0
        while (i < frames && start + i < envelope.frames) {
            val bucket = ((start + i) * BARS / envelope.frames).toInt()
            val offset = pcm.position() + i * stride
            var level = abs(pcm.getShort(offset).toInt())
            if (stride == 4) level = maxOf(level, abs(pcm.getShort(offset + 2).toInt()))
            if (level > envelope.peaks[bucket]) envelope.peaks.set(bucket, level)
            i += 16
        }
    }

    fun peaks(id: String) = current?.takeIf { it.id == id }?.peaks

    companion object { const val BARS = 96 }
}
