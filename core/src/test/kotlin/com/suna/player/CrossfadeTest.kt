package com.suna.player

import com.suna.player.playback.Crossfade
import com.suna.player.playback.Overlap
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class CrossfadeTest {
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
