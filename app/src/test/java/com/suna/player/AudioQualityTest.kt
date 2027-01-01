package com.suna.player

import com.suna.player.data.StreamInfo
import com.suna.player.data.audioDetails
import com.suna.player.data.withSourceDepth
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class AudioQualityTest {
    private val stereo = StreamInfo("audio/raw", 96_000, 2)
    private val flac = stereo.copy(mime = "audio/flac")

    private fun streamInfo(bits: Int = 24) = ByteBuffer.allocate(42).apply {
        put("fLaC".toByteArray()).putInt(Int.MIN_VALUE + 34)
        putShort(4096).putShort(4096)
        putInt(18, (96_000 shl 12) or (1 shl 9) or ((bits - 1) shl 4))
    }.array()

    private fun wave(extended: Boolean = false): ByteArray {
        val length = if (extended) 40 else 16
        val width = if (extended) 32 else 24
        val block = width / 4
        return ByteBuffer.allocate(30 + length).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(capacity() - 8).put("WAVE".toByteArray())
            put("JUNK".toByteArray()).putInt(1).put(12).put(0) // odd-sized metadata and padding
            put("fmt ".toByteArray()).putInt(length)
            putShort((if (extended) 0xfffe else 1).toShort()).putShort(2).putInt(96_000)
            putInt(96_000 * block).putShort(block.toShort()).putShort(width.toShort())
            if (extended) {
                putShort(22).putShort(24).putInt(3)
                putInt(1).putShort(0).putShort(16)
                put(byteArrayOf(-128, 0, 0, -86, 0, 56, -101, 113))
            }
        }.array()
    }

    @Test fun readsFlacStreamInfoOnlyWhenTheExtractorAgrees() {
        for (bits in listOf(8, 16, 20, 24, 32)) {
            val input = (streamInfo(bits) + ByteArray(1000)).inputStream()
            assertEquals(bits, flac.withSourceDepth(input).bitDepth)
            assertEquals(1000, input.available())
        }
        assertEquals(0, flac.copy(channels = 1).withSourceDepth(streamInfo().inputStream()).bitDepth)
        assertEquals(0, flac.copy(rate = 44_100).withSourceDepth(streamInfo().inputStream()).bitDepth)
        assertEquals(0, flac.withSourceDepth(streamInfo(3).inputStream()).bitDepth)
        assertEquals(0, flac.withSourceDepth(streamInfo().also { it[4] = 1 }.inputStream()).bitDepth)
    }

    @Test fun recognizesNativeFlacWhenAndroidExposesDecodedPcm() {
        val header = streamInfo().also { it[4] = 0 } // another metadata block follows
        val input = (header + ByteArray(1000)).inputStream()
        val source = stereo.withSourceDepth(input)
        assertEquals(flac.copy(bitDepth = 24), source)
        assertEquals("FLAC", source.codec)
        assertEquals(listOf("24-bit", "96 kHz", "Stereo"), source.audioDetails())
        assertEquals(1000, input.available())
        for (invalid in listOf(
            header.copyOf(41),
            header.clone().also { it[0] = 0 },
            header.clone().also { it[7] = 35 },
            header.clone().also { it[8] = 0 }, // block size below 16
            header.clone().also { it[10] = 1 }, // maximum below minimum
            header.clone().also { it[18] = 0 }, // sample rate mismatch
            header.clone().also { it[20] = 0 }, // mono header for a stereo track
        )) assertSame(stereo, stereo.withSourceDepth(invalid.inputStream()))
    }

    @Test fun readsPcmPrecisionInsteadOfTheWidthOfAnExtensibleContainer() {
        for (extended in listOf(false, true)) {
            val source = stereo.withSourceDepth(wave(extended).inputStream())
            assertEquals(listOf("24-bit", "96 kHz", "Stereo"), source.audioDetails())
        }
        val floating = wave(true).also { it[54] = 3 }
        assertEquals(0, stereo.withSourceDepth(floating.inputStream()).bitDepth)
        val invalidBits = wave(true).also { it[48] = 33 }
        assertEquals(0, stereo.withSourceDepth(invalidBits.inputStream()).bitDepth)
        assertEquals(0, stereo.withSourceDepth(wave().also { it[42] = 4 }.inputStream()).bitDepth)
    }

    @Test fun truncatedHeadersAndOutOfBoundsChunksNeverProduceABitDepth() {
        for ((stream, prefix) in listOf(flac to streamInfo(), stereo to wave(), stereo to wave(true))) {
            for (length in prefix.indices) {
                assertEquals(0, stream.withSourceDepth(prefix.inputStream(0, length)).bitDepth)
            }
        }
        val header = wave().also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(16, Int.MAX_VALUE) }
        val input = (header + ByteArray(100_000)).inputStream()
        assertEquals(0, stereo.withSourceDepth(input).bitDepth)
        assertEquals(header.size + 100_000 - 65_536, input.available())
    }

    @Test fun partialReadsSupportPipesAndLossyFormatsNeverGetABitDepth() {
        val slow = object : ByteArrayInputStream(wave()) {
            override fun read(bytes: ByteArray, offset: Int, length: Int) = super.read(bytes, offset, minOf(length, 3))
        }
        assertEquals(24, stereo.withSourceDepth(slow).bitDepth)
        val input = wave().inputStream()
        val mp3 = StreamInfo("audio/mpeg", 44_100, 1, bitrate = 192_000).withSourceDepth(input)
        assertEquals(wave().size, input.available())
        assertEquals(listOf("44.1 kHz", "Mono", "192 kbps"), mp3.audioDetails())
        assertTrue(StreamInfo("audio/aac").audioDetails().isEmpty())
    }
}
