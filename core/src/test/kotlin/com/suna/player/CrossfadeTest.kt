package com.suna.player

import com.suna.player.playback.Crossfade
import com.suna.player.playback.Overlap
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CrossfadeTest {
    @Test fun aHandoffIsIndependentOfDecoderChunkBoundaries() {
        fun mix(chunks: List<Int>): ByteArray {
            val fade = tail()
            assertNull(fade.finish("b", 8000, 2))
            fade.start("b", 0, 5_000_000, 8000, 2)
            val output = ByteBuffer.allocate(chunks.sum() * 4)
            chunks.forEach { frames ->
                val block = pcm(frames, -10000)
                fade.process(block, block.remaining())
                output.put(block)
            }
            assertEquals(8000L, fade.mixedFrames)
            return output.array()
        }
        assertArrayEquals(mix(listOf(8200)), mix(listOf(1, 2047, 1000, 4951, 201)))
    }

    @Test fun unsupportedAndLateStartsNeverHoldAudio() {
        fun passthrough(rate: Int = 8000, channels: Int = 2, start: Long = 4_000_000,
            duration: Long = 5_000_000, seconds: Int = 1, frames: Int = 8000) {
            val fade = Crossfade()
            fade.request = Overlap("a", "b", seconds)
            fade.start("a", start, duration, rate, channels)
            val buffer = pcm(frames, -1024, channels)
            val bytes = buffer.remaining()
            assertNull(fade.beforeInput(bytes))
            fade.process(buffer, bytes)
            assertEquals(bytes, buffer.remaining())
            assertNull(fade.finish("b", rate, channels))
            assertEquals(0L, fade.mixedFrames)
        }
        passthrough(rate = 96000)
        passthrough(rate = 4000)
        passthrough(channels = 6)
        passthrough(duration = 0)
        passthrough(duration = 86_400_000_001L)
        passthrough(duration = 2_900_000, start = 1_900_000)
        passthrough(start = 4_500_000)
        passthrough(start = 0, frames = 100)
        passthrough(seconds = 0)
        passthrough(seconds = 5)
        passthrough(frames = 10001)
    }

    @Test fun excessDataAndShortTailsReturnEveryFrameExactlyOnce() {
        val fade = tail()
        assertFalse(fade.isSelectedBoundary(0))
        assertEquals(32000, checkNotNull(fade.beforeInput(8004)).remaining())
        assertNull(fade.beforeInput(8004))
        assertNull(fade.finish("b", 8000, 2))
        fade.start("a", 4_000_000, 5_000_000, 8000, 1)
        val short = pcm(3999, 1400, 1)
        fade.process(short, short.remaining())
        val restored = checkNotNull(fade.finish("b", 8000, 1))
        assertEquals(7998, restored.remaining())
        while (restored.hasRemaining()) assertEquals(1400, restored.short.toInt())
    }

    private fun pcm(frames: Int, sample: Int, channels: Int = 2): ByteBuffer {
        val data = ByteBuffer.allocate(frames * channels * 2).order(ByteOrder.nativeOrder())
        repeat(frames * channels) { data.putShort(sample.toShort()) }
        data.flip()
        return data
    }

    private fun tail(): Crossfade {
        val fade = Crossfade()
        fade.request = Overlap("a", "b", 1)
        fade.start("a", 3_500_000, 5_000_000, 8000, 2)
        val start = pcm(5000, 24000)
        fade.process(start, start.remaining())
        assertEquals(4000 * 4, start.remaining())
        val end = pcm(7000, 24000)
        fade.process(end, end.remaining())
        assertFalse(end.hasRemaining())
        return fade
    }

    @Test fun complementaryStereoMixDoesNotClipAndEndsExactlyOnIncomingAudio() {
        val fade = tail()
        assertNull(fade.finish("b", 8000, 2))
        fade.start("b", 0, 5_000_000, 8000, 2)
        val incoming = pcm(8100, -24000)
        fade.process(incoming, incoming.remaining())
        assertEquals(8000L, fade.mixedFrames)
        assertEquals(24000, incoming.getShort(0).toInt())
        assertTrue(kotlin.math.abs(incoming.getShort(4000 * 4).toInt()) < 10)
        assertEquals(-24000, incoming.getShort(7999 * 4).toInt())
        assertEquals(-24000, incoming.getShort(8099 * 4).toInt())
        var last = 24000
        repeat(8100) {
            val sample = incoming.short.toInt()
            assertEquals(sample, incoming.short.toInt())
            assertTrue(sample <= last && sample >= -24000)
            last = sample
        }
    }

    @Test fun incompatibleStreamsAndCancelsReleaseEverySample() {
        listOf(tail().finish("c", 8000, 2), tail().finish("b", 44100, 2),
            tail().finish(null, 8000, 2), tail().finish("b", 8000, 1),
            tail().apply { request = null }.beforeInput(44)).forEach { buffer ->
            val data = checkNotNull(buffer)
            assertEquals(8000 * 4, data.remaining())
            while (data.hasRemaining()) assertEquals(24000, data.short.toInt())
        }
    }

    @Test fun lateMp3BufferIsKeptOnlyForTheSelectedBoundary() {
        val fade = tail()
        assertFalse(fade.isSelectedBoundary(3_000_000))
        assertTrue(fade.isSelectedBoundary(5_000_000))
        val last = pcm(1, 128)
        assertNull(fade.beforeInput(last.remaining()))
        fade.process(last, last.remaining())
        assertFalse(last.hasRemaining())
        assertNull(fade.finish("b", 8000, 2))
        assertFalse(fade.isSelectedBoundary(5_000_000))
        fade.start("b", 0, 5_000_000, 8000, 2)
        val opening = pcm(8100, -12000)
        fade.process(opening, opening.remaining())
        assertEquals(8001L, fade.mixedFrames)
        assertEquals(24000, opening.getShort(0).toInt())
        assertEquals(-12000, opening.getShort(8000 * 4).toInt())
        assertFalse(tail().apply { request = null }.isSelectedBoundary(5_000_000))
    }

    @Test fun seekingCannotReplayAnOldTail() {
        val fade = tail()
        fade.finish("b", 8000, 2)
        fade.start("b", 2_000_000, 5_000_000, 8000, 2)
        val incoming = pcm(512, 500)
        fade.process(incoming, incoming.remaining())
        assertEquals(0, fade.mixedFrames)
        assertEquals(500, incoming.short.toInt())
    }
}
