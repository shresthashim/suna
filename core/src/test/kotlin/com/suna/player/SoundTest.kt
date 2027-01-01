package com.suna.player

import com.suna.player.playback.*
import java.nio.ByteBuffer
import kotlin.math.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SoundTest {
    @Test fun monoNormalizationNeverBoostsSilenceOrQuietIntrosAndReleasesAfterPeaks() {
        val stage = PcmStage(8000, 1)
        val sound = Sound(enabled = true, normalize = true)
        fun block(sample: Int, frames: Int): ByteBuffer {
            val input = ByteBuffer.allocate(frames * 2)
            repeat(frames) { input.putShort(sample.toShort()) }
            input.flip()
            val output = ByteBuffer.allocate(input.remaining())
            val peak = stage.process(input, output, sound, null, false)
            assertTrue(peak in 0f..1f)
            assertEquals(frames * 2, output.position())
            return output.flip()
        }
        assertEquals(0, block(0, 1000).short.toInt())
        val intro = block(500, 8000)
        while (intro.hasRemaining()) assertEquals(500, intro.short.toInt())
        val dense = block(28000, 16000)
        assertTrue(dense.getShort(0) > 27000)
        assertTrue(dense.getShort(dense.limit() - 2).toInt() in 13752..13773)
        val release = block(500, 32000)
        assertTrue(release.getShort(0).toInt() in 230..260)
        assertEquals(500, release.getShort(release.limit() - 2).toInt())
    }

    @Test fun replayGainIsBoundedAndDisabledProfilesStayTransparent() {
        val bytes = ByteBuffer.allocate(32000).apply { repeat(16000) { putShort(6000) } }.array()
        fun last(gain: Float, profile: Sound = Sound(true, normalize = true)): Int {
            val output = ByteBuffer.allocate(bytes.size)
            PcmStage(8000, 1).process(ByteBuffer.wrap(bytes), output, profile, gain, true)
            return output.getShort(bytes.size - 2).toInt()
        }
        assertEquals(6000, last(6f, Sound(enabled = true)))
        assertEquals(6000, last(Float.NaN))
        assertEquals(6000, last(Float.POSITIVE_INFINITY))
        assertEquals(last(6f), last(30f))
        assertEquals(last(-18f), last(-70f))
        assertTrue(last(-6f) in 3000..3010)
    }

    @Test fun equalizationAndLevelingDoNotDependOnTheDecoderBufferSize() {
        val input = Random(7).nextBytes(48000)
        val sound = Sound(enabled = true, bass = -3, treble = 4, preamp = 1, loudness = 2, normalize = true)
        val stage = PcmStage(48000, 2)
        val split = ByteBuffer.allocate(input.size)
        var start = 0
        while (start < input.size) {
            val count = minOf(1028, input.size - start)
            stage.process(ByteBuffer.wrap(input, start, count), split, sound, null, true)
            start += count
        }
        assertArrayEquals(render(input, sound).array(), split.array())
        assertEquals("Custom", Sound(true, bands = List(9) { 1 }).preset)
        assertEquals(Sound(), Sound.parse("1,2,3"))
    }

    private fun render(bytes: ByteArray, sound: Sound, meter: Boolean = true): ByteBuffer {
        val out = ByteBuffer.allocate(bytes.size)
        val peak = PcmStage(48000, 2).process(ByteBuffer.wrap(bytes), out, sound, null, meter)
        assertTrue(peak in 0f..1f)
        assertEquals(bytes.size, out.position())
        out.flip()
        return out
    }

    @Test fun dryAndMeterAreBitExact() {
        val data = Random(42).nextBytes(131072)
        assertArrayEquals(data, render(data, Sound(), false).array())
        assertArrayEquals(data, render(data, Sound(), true).array())
        assertArrayEquals(data, render(data, Sound(enabled = true), true).array())
    }

    @Test fun everyPresetRoundTripsAndProtectsFullScale() {
        val bytes = Random(2).nextBytes(65536)
        for ((key, bands) in presets) {
            val sound = Sound(true, bands, preamp = 6, width = 160, loudness = 6)
            assertEquals(key, Sound.parse(sound.pack()).preset)
            val data = render(bytes, sound).asShortBuffer()
            while (data.hasRemaining()) assertTrue(abs(data.get().toInt()) < 32767)
        }
        assertEquals(Sound(), Sound.parse("not an effect"))
    }

    @Test fun balanceAndWidthAreSmoothed() {
        val input = ByteBuffer.allocate(48000 * 4)
        repeat(48000) { input.putShort(12000).putShort(-6000) }
        val mono = render(input.array(), Sound(true, width = 0))
        assertEquals(mono.getShort(mono.limit()-4), mono.getShort(mono.limit()-2))
        val right = render(input.array(), Sound(true, balance = 100))
        assertEquals(0, right.getShort(right.limit()-4).toInt())
        assertEquals(-6000, right.getShort(right.limit()-2).toInt())
    }
}
