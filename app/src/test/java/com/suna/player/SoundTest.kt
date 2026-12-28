package com.suna.player

import com.suna.player.playback.*
import java.nio.ByteBuffer
import kotlin.math.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SoundTest {
    @Test fun embeddedLyricsDecodeUtf8AndRejectTruncation() {
        val data = byteArrayOf(3, 101, 110, 103, 0) + "सुन".toByteArray()
        assertEquals("सुन", unsynchronizedLyrics(data))
        assertNull(unsynchronizedLyrics(byteArrayOf(0, 1)))
        assertNull(unsynchronizedLyrics(byteArrayOf(9, 0, 0, 0, 0)))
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
