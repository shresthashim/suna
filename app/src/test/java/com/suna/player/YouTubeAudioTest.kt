package com.suna.player

import com.suna.player.online.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class YouTubeAudioTest {
    private val url = "https://media.googlevideo.com/videoplayback?id=recording&mime=audio%2Fmp4"

    @Test fun onlyTheDirectFileEndpointAcceptsQueryFormAudioUrls() {
        assertEquals(url, directAudioAddress(url))
        assertThrows(UnavailableMusic::class.java) { mediaAddress(url, false) }
        for (bad in listOf(
            url.replace("https:", "http:"), url.replace("media.", "evil@media."),
            url.replace("media.", "not"), url.replace(".com/", ".com.attacker.org/"),
            url.replace(".com/", ".com:8080/"), url.replace("playback", "playback/path"),
            url.replace("playback", "playback/%2E%2E"), url.substringBefore("?"), "$url#id",
            "file:///storage/emulated/0/Music/recording.m4a", url + "x".repeat(8192),
        )) assertThrows(UnavailableMusic::class.java) { directAudioAddress(bad) }
    }

    @Test fun retryTechnicalFailureOnceWithoutRepeatingSuccessOrEmptyResults() = runBlocking {
        var attempts = 0
        suspend fun load(error: Exception? = null): String = withMusicFallback({
            if (error != null) throw error
            ""
        }, { attempts++; "recovered" })
        assertEquals("", load())
        assertEquals(0, attempts)
        for (error in listOf(CatalogError(503), IOException(), UnavailableMusic(MusicIssue.Service))) {
            assertEquals("recovered", load(error))
        }
        assertEquals(3, attempts)
        for (error in listOf(
            CatalogError(403), CatalogError(401), CatalogError(404), CatalogError(429), InterruptedIOException(),
            CancellationException(), UnavailableMusic(), UnavailableMusic(MusicIssue.SignIn), OriginalTooLarge(),
            DownloadUnavailable(),
        )) {
            assertSame(error, runCatching { load(error) }.exceptionOrNull())
        }
        assertEquals(3, attempts)
    }

    @Test fun cancellationAndTheOriginalErrorSurviveAnEmptyFallback() = runBlocking {
        val error = IOException()
        val caught = runCatching {
            withMusicFallback<String>({ throw error }, { null })
        }.exceptionOrNull()
        assertSame(error, caught)
        var ran = false
        val work = launch {
            withMusicFallback<String>({ awaitCancellation() }, { ran = true; "unexpected" })
        }
        yield()
        work.cancelAndJoin()
        assertFalse(ran)
    }

    private val frame = byteArrayOf(-1, -15, 0x50, -128, 1, 0x7f, -4, 1, 2, 3, 4)
    private val timed = byteArrayOf(73, 68, 51, 3, 0, 0, 0, 0, 0, 1, 42)

    @Test fun adtsKeepsTheOriginalFramesAndRemovesOnlySegmentTimestamps() {
        val sink = ByteArrayOutputStream()
        val writer = AdtsWriter(sink)
        assertEquals(22L, writer.append(timed + frame + frame))
        assertEquals(33L, writer.append(timed + frame))
        assertEquals(44L, writer.append(frame))
        assertArrayEquals(frame + frame + frame + frame, sink.toByteArray())
    }

    @Test fun partialFramesDiscontinuitiesAndCorruptTimestampsCannotPublish() {
        val sink = ByteArrayOutputStream()
        val writer = AdtsWriter(sink)
        writer.append(frame)
        for (invalid in listOf(
            timed, timed.copyOf(10), timed.clone().apply { this[9] = -1 } + frame,
            frame + frame.copyOf(10), frame.copyOf(5), frame.clone().apply { this[1] = -5 },
            frame.clone().apply { this[2] = 0x4c }, frame.clone().apply { this[4] = 0 },
            frame.clone().apply { this[3] = 64 }, "not audio".toByteArray(),
        )) assertThrows(DownloadUnavailable::class.java) { writer.append(invalid) }
        assertArrayEquals(frame, sink.toByteArray())
    }
}
