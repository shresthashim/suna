package com.suna.player

import com.suna.player.playback.Waveform
import com.suna.player.ui.scrubPosition
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class WaveformTest {
    @Test fun tracksStereoPeaksAcrossSeeksWithoutTouchingInputOrCrossingTracks() {
        val wave = Waveform().apply { visible = true }
        wave.start("a", 0, 1_000_000, 8000, 2)
        val buffer = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(12).putShort(15).putShort(Short.MIN_VALUE).apply { position(4) }
        val original = buffer.array().clone()
        wave.read(buffer)
        assertEquals(4, buffer.position())
        assertArrayEquals(original, buffer.array())
        assertEquals(32768, wave.peaks("a")!![0])
        wave.start("a", 500_000, 1_000_000, 8000, 2)
        wave.read(buffer.putShort(6, -100))
        assertEquals(100, wave.peaks("a")!![Waveform.BARS / 2])
        assertEquals(32768, wave.peaks("a")!![0])
        wave.start("b", 0, 1_000_000, 8000, 2)
        assertNull(wave.peaks("a"))
        assertEquals(0, wave.peaks("b")!![0])
        wave.start(null, 0, 0, 0, 0)
        wave.read(buffer)
        assertNull(wave.peaks("b"))
    }

    @Test fun hiddenAudioKeepsTimeWithoutSamplingAndInvalidFormatsAreIgnored() {
        val wave = Waveform()
        val data = ByteBuffer.allocate(8000).apply { putShort(0, 123) }
        wave.start("mono", 0, 1_000_000, 8000, 1)
        wave.read(data)
        wave.visible = true
        wave.read(data)
        wave.read(data)
        assertEquals(0, wave.peaks("mono")!![0])
        assertEquals(123, wave.peaks("mono")!![Waveform.BARS / 2])
        wave.start("mono", 0, Long.MAX_VALUE, 8000, 1)
        assertNull(wave.peaks("mono"))
        wave.start("surround", 0, 1_000_000, 48000, 6)
        wave.read(data)
        assertNull(wave.peaks("surround"))
    }

    @Test fun fineScrubbingMovesOneTenthAsFarAndClampsAtBothEnds() {
        assertEquals(.9f, scrubPosition(.5f, 40f, 100f, false), .0001f)
        assertEquals(.54f, scrubPosition(.5f, 40f, 100f, true), .0001f)
        assertEquals(0f, scrubPosition(.5f, -80f, 100f, false))
        assertEquals(1f, scrubPosition(.5f, 100f, 0f, true))
    }
}
