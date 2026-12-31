package com.suna.player.playback

import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class Overlap(val from: String, val to: String, val seconds: Int)

/**
 * Keeps only the outgoing tail of a known, local PCM stream. A normal gapless
 * reconfiguration presents the next format before draining the current one.
 * With no compatible successor we return the tail intact to the audio sink.
 * Seeking flushes the processor without draining, discarding obsolete audio.
 */
class Crossfade {
    @Volatile var request: Overlap? = null
    @Volatile var mixedFrames = 0L
        private set

    private var id: String? = null
    private var duration = 0L
    private var streamDurationUs = 0L
    private var position = 0L
    private var channels = 0
    private var rate = 0
    private var disabled = false
    private var holding: ByteBuffer? = null
    private var target: Overlap? = null
    private var incoming: ByteBuffer? = null
    private var prepared: String? = null

    // A stream offset exactly one duration ahead can precede the last decoded
    // buffer on OMX. Only bridge a live, explicitly requested handoff.
    fun isSelectedBoundary(deltaUs: Long) = holding != null && request == target &&
        deltaUs > 0 && deltaUs == streamDurationUs

    fun start(source: String?, offsetUs: Long, durationUs: Long, sampleRate: Int, channelCount: Int) {
        streamDurationUs = durationUs
        val continuing = incoming?.position() == 0 && source != null && prepared == source &&
            channelCount == channels && sampleRate == rate && offsetUs in -500_000..500_000
        if (!continuing) {
            incoming = null
            prepared = null
        }
        id = source
        channels = channelCount
        rate = sampleRate
        disabled = rate !in 8_000..48_000 || channels !in 1..2 || durationUs !in 1..86_400_000_000L
        duration = if (disabled) 0 else durationUs * rate / 1_000_000
        position = offsetUs.coerceIn(0, 86_400_000_000L) * rate / 1_000_000
        holding = null
        target = null
    }

    /** If a look-ahead is cancelled or metadata was short, prepend every retained frame. */
    fun beforeInput(length: Int): ByteBuffer? {
        val buffer = holding ?: return null
        if (request == target && length <= buffer.remaining()) return null
        disabled = true
        return releaseTail()
    }

    fun process(pcm: ByteBuffer, newBytes: Int) {
        if (channels !in 1..2) return
        val frameBytes = channels * 2
        val first = position
        position += newBytes / frameBytes
        incoming?.let { old ->
            val start = pcm.position()
            val end = minOf(pcm.remaining(), old.remaining()) / frameBytes
            val total = old.limit() / frameBytes
            for (index in 0 until end) {
                val t = (old.position() / frameBytes).toFloat() / (total - 1).coerceAtLeast(1)
                // Complementary smoothstep weights sum to one, including correlated peaks.
                val alpha = t * t * (3f - 2f * t)
                repeat(channels) { channel ->
                    val offset = start + index * frameBytes + channel * 2
                    val a = old.short.toInt()
                    val b = pcm.getShort(offset).toInt()
                    pcm.putShort(offset, (a + (b - a) * alpha).toInt().coerceIn(-32768, 32767).toShort())
                }
            }
            mixedFrames += end
            if (!old.hasRemaining()) {
                incoming = null
                prepared = null
            }
        }
        if (disabled || incoming != null) return
        val plan = request ?: return
        if (plan.from != id || plan.seconds !in 1..4) return
        val frames = plan.seconds * rate
        if (duration < 2L * frames + rate) return
        val cutoff = duration - frames
        if (position <= cutoff) return
        // Don't start an overlap after seeking directly into the tail.
        if (holding == null && first > cutoff) return
        val prefix = (cutoff - first).coerceAtLeast(0).toInt() * frameBytes
        val maxBytes = (frames + rate / 4) * frameBytes
        if (pcm.remaining() - prefix > maxBytes) return
        val buffer = holding ?: ByteBuffer.allocateDirect(maxBytes).order(ByteOrder.nativeOrder()).also {
            holding = it
            target = plan
        }
        // Use Buffer's Android signatures, even when compiling against a desktop JDK
        // that also has covariant ByteBuffer overloads for position, limit and flip.
        val bounds: Buffer = pcm
        val start = bounds.position()
        bounds.position(start + prefix)
        buffer.put(pcm)
        bounds.limit(start + prefix)
        bounds.position(start)
    }

    fun finish(next: String?, sampleRate: Int, channelCount: Int): ByteBuffer? {
        val plan = target
        val buffer = holding ?: return null
        val overlap = plan != null && request == plan && plan.to == next &&
            sampleRate == rate && channelCount == channels &&
            buffer.position() >= rate * channels // At least half a second of valid audio.
        val tail = releaseTail()
        if (!overlap) return tail
        incoming = tail
        prepared = next
        return null
    }

    private fun releaseTail(): ByteBuffer? {
        val tail = holding
        holding = null
        target = null
        val bounds: Buffer? = tail
        bounds?.flip()
        return tail
    }
}
