package com.suna.player

import com.suna.player.data.streamResult
import com.suna.player.data.Item
import com.suna.player.data.Media
import com.suna.player.data.Provider
import com.suna.player.data.youtubeResult
import com.suna.player.data.canDownloadIn
import com.suna.player.online.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class OriginalTest {
    @Test fun parallelTransferIsAChoiceForOneEligibleYouTubeFileOnly() {
        val track = youtubeResult("onlineSong1", "Amber light", "Mira", "", 180, null)!!
        val opus = DownloadFormat(OriginalType.Opus, MIN_RANGE_BYTES, 128000)
        val small = DownloadFormat(OriginalType.M4a, MIN_RANGE_BYTES - 1, 72000)
        val aac = DownloadFormat(OriginalType.Aac, -1, 0)
        val file = Original(track, opus.type, opus.bytes, opus.bitrate, listOf(opus, small, aac))
        assertTrue(file.canUseRanges)
        assertFalse(file.parallel)
        for (other in listOf(small, aac)) {
            val selected = file.copy(parallel = true).choose(other)
            assertFalse(selected.canUseRanges)
            assertFalse(selected.parallel)
            assertFalse(selected.choose(opus).parallel)
        }
        assertFalse(file.copy(bytes = MAX_ORIGINAL + 1).canUseRanges)
        assertFalse(file.copy(bytes = -1).canUseRanges)
        assertFalse(file.copy(track = streamResult("song1", "Amber light", "Mira", "", 180, null)!!).canUseRanges)
    }

    @Test fun downloadActionsAlwaysBelongToTheDisplayedRecordingAndCatalog() {
        val youtube = youtubeResult("onlineSong1", "Amber light", "Mira", "", 180, null)!!
        val audius = streamResult("sunafile", "Amber light", "Mira", "", 180, null)!!
        val original = audius.copy(downloadable = true)
        assertTrue(youtube.canDownloadIn(Provider.YouTube))
        assertFalse(youtube.canDownloadIn(Provider.Audius))
        assertFalse(audius.canDownloadIn(Provider.Audius))
        assertFalse(original.canDownloadIn(Provider.YouTube))
        assertTrue(original.canDownloadIn(Provider.Audius))
        val local = Item(Media("content://media/1", "store:external:false", "recording.wav", "Music", false,
            title = "Private recording", duration = 30_000))
        assertFalse(original.copy(item = local).canDownloadIn(Provider.Audius))
    }

    @Test fun genericBinaryRequiresAKnownSuffixAndNeverOverridesAnExplicitType() {
        assertEquals("flac", originalExtension("master.FLAC"))
        assertNull(originalExtension("master.flac.exe"))
        assertNull(originalExtension("flac"))
        assertEquals(OriginalType.Flac, downloadType("application/octet-stream; charset=binary", "flac"))
        assertEquals(OriginalType.Mp3, downloadType("audio/mpeg", "flac"))
        assertNull(downloadType("application/octet-stream", "exe"))
        assertNull(downloadType("application/octet-stream", null))
        assertNull(downloadType("text/html", "flac"))
    }

    @Test fun validateContainerBeforeWritingAndKeepEveryOriginalByte() {
        val headers = listOf(
            OriginalType.Wave to "RIFF....WAVE".toByteArray(),
            OriginalType.Flac to "fLaC".toByteArray() + byteArrayOf(-128, 0, 0, 34),
            OriginalType.Aiff to "FORM....AIFF".toByteArray(),
            OriginalType.M4a to "....ftypM4A ".toByteArray(),
            OriginalType.Mp3 to "ID3".toByteArray(),
            OriginalType.Mp3 to byteArrayOf(-1, -5),
            OriginalType.Aac to byteArrayOf(-1, -15),
            OriginalType.Ogg to "OggS".toByteArray(),
            OriginalType.Opus to "OggS".toByteArray(),
        )
        for ((type, header) in headers) {
            val original = header + ByteArray(128)
            val input = original.inputStream().buffered()
            input.checkContainer(type)
            assertArrayEquals(original, input.readBytes())
            assertThrows(DownloadUnavailable::class.java) {
                "<html>server error</html>".byteInputStream().buffered().checkContainer(type)
            }
            assertThrows(DownloadUnavailable::class.java) {
                header.inputStream().buffered().checkContainer(type)
            }
        }
        assertThrows(DownloadUnavailable::class.java) {
            ("RIFF....WAVE".toByteArray() + ByteArray(64)).inputStream().buffered().checkContainer(OriginalType.Flac)
        }
    }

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
