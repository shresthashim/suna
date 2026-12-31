package com.suna.player

import com.suna.player.data.streamResult
import com.suna.player.online.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class OriginalTest {
    @Test fun originalExtensionComesFromAudioMimeAndNeverFromTheTitle() {
        val hit = streamResult("song1", "../track.exe", "A/B\u202e", "", 8, null)!!
        val file = Original(hit, OriginalType.Wave, 300)
        assertFalse(file.filename.contains('/'))
        assertFalse(file.filename.contains('\u202e'))
        assertTrue(file.filename.endsWith(".wav"))
        assertEquals(OriginalType.Wave, audioType("Audio/Wave; bitrate=320"))
        assertEquals(OriginalType.Mp3, audioType("audio/mpeg"))
        assertNull(audioType("text/html"))
        assertNull(audioType("application/octet-stream"))
    }

    @Test fun copyReportsRealBytesAndSupportsUnknownLength() {
        val sample = ByteArray(70_000) { (it % 127).toByte() }
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<Long>()
        copyOriginal(sample.inputStream(), output, -1L, { true }) { progress.add(it) }
        assertArrayEquals(sample, output.toByteArray())
        assertEquals(70_000L, progress.last())
    }

    @Test fun copyRejectsTruncatedOversizedAndEmptyFiles() {
        for ((count, total) in listOf(30 to 40L, 30 to 12L, 0 to -1L, 100 to MAX_ORIGINAL + 1)) {
            assertThrows(IOException::class.java) {
                copyOriginal(ByteArray(count).inputStream(), ByteArrayOutputStream(), total, { true }) {}
            }
        }
    }

    @Test fun revokingAccessDuringReadPreventsTheWrite() {
        val output = ByteArrayOutputStream()
        var checks = 0
        assertThrows(IOException::class.java) {
            copyOriginal(ByteArray(22).inputStream(), output, 22L, { checks++ == 0 }) {}
        }
        assertEquals(0, output.size())
    }
}
