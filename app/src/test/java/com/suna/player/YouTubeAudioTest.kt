package com.suna.player

import com.suna.player.online.*
import java.io.ByteArrayOutputStream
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

    @Test fun completeFramesStillHaveToCoverTheDeclaredAudioDuration() {
        val writer = AdtsWriter(ByteArrayOutputStream())
        assertThrows(DownloadUnavailable::class.java) { writer.finish(100) }
        repeat(44) { writer.append(frame) }
        writer.finish(1022)
        assertThrows(DownloadUnavailable::class.java) { writer.finish(4100) }
        assertThrows(DownloadUnavailable::class.java) { writer.finish(480) }
        // A frame can contain more than one 1024-sample block.
        val multiple = frame.clone().apply { this[6] = -3 }
        repeat(44) { writer.append(multiple) }
        writer.finish(3065)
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
