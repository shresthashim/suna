package com.suna.player

import com.suna.player.data.Provider
import com.suna.player.data.streamResult
import com.suna.player.data.youtubeResult
import com.suna.player.online.*
import com.suna.player.downloads.alternativeAfter
import com.suna.player.downloads.downloadMessage
import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class DownloadFailureTest {
    private val track = youtubeResult("onlineSong1", "Amber light", "Mira", "", 180, null)!!
        .copy(downloadable = true)
    private val opus = DownloadFormat(OriginalType.Opus, 3_001_000, 132000)
    private val m4a = DownloadFormat(OriginalType.M4a, 3_000_000, 128000)
    private val aac = DownloadFormat(OriginalType.Aac, -1, 0)
    private val file = Original(track, opus.type, opus.bytes, opus.bitrate, listOf(opus, m4a, aac), parallel = true)

    @Test fun aFileRefusalSuggestsASeparateAacSaveWithoutReusingTheFileOrSpeedChoice() {
        for (first in listOf(opus, m4a)) {
            val attempted = file.choose(first)
            for (failure in listOf(AudioFileError(403), AudioFileError(404), AudioFileError(410),
                    AudioFileChanged(), DownloadUnavailable())) {
                val next = checkNotNull(attempted.alternativeAfter(failure))
                assertEquals(track, next.track)
                assertEquals(OriginalType.Aac, next.type)
                assertEquals(-1L, next.bytes)
                assertEquals(0, next.bitrate)
                assertFalse(next.parallel)
                assertTrue(next.filename.endsWith(".aac"))
                assertFalse(first in next.choices)
                val remaining = next.choices.single { it.type != OriginalType.Aac }
                val last = checkNotNull(next.choose(remaining).alternativeAfter(failure))
                assertEquals(listOf(aac), last.choices)
                assertNull(last.alternativeAfter(failure))
            }
        }
    }

    @Test fun noInventedOptionsOrCrossServiceRecovery() {
        val failure = AudioFileError(403)
        assertEquals(m4a.type, file.copy(choices = listOf(opus, m4a)).alternativeAfter(failure)?.type)
        assertNull(file.copy(choices = listOf(opus)).alternativeAfter(failure))
        val audius = streamResult("audius1", "Amber light", "Mira", "", 180, null)!!
        assertNull(file.copy(track = audius).alternativeAfter(failure))
    }

    @Test fun catalogRefusalsRateLimitsOptOutAndStorageErrorsDoNotChangeFormats() {
        for (failure in listOf(CatalogError(403), CatalogError(404), AudioFileError(401), AudioFileError(429),
                AudioFileError(503), UnavailableMusic(MusicIssue.SignIn), UnavailableMusic(), OriginalTooLarge(),
                IOException("Private folder"), CancellationException())) {
            assertNull(file.alternativeAfter(failure))
        }
    }

    @Test fun downloadErrorsIdentifyTheCauseAndNeverEchoTheConnectionOrLocalPath() {
        fun message(error: Exception) = downloadMessage(Provider.YouTube, error, OriginalType.Opus)
        assertEquals("YouTube Music declined the Opus download (403).", message(AudioFileError(403)))
        assertTrue(message(OriginalTooLarge()).contains("256 MiB"))
        assertTrue(message(UnavailableMusic(MusicIssue.SignIn)).contains("sign-in"))
        assertTrue(message(CatalogError(429)).contains("too many requests"))
        assertTrue(message(AudioFileChanged()).contains("changed"))
        assertTrue(message(DownloadUnavailable()).contains("verify"))
        assertTrue(downloadMessage(Provider.Audius, DownloadUnavailable()).contains("Audius"))
        assertFalse(message(IOException("https://private.test/track")).contains("private"))
        assertFalse(downloadMessage(Provider.YouTube, IOException("/secret/folder")).contains("secret"))
    }
}
