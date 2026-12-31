package com.suna.player

import com.suna.player.playback.unsynchronizedLyrics
import org.junit.Assert.*
import org.junit.Test

class TagsTest {
    @Test fun embeddedLyricsDecodeUtf8AndRejectTruncation() {
        val data = byteArrayOf(3, 101, 110, 103, 0) + "सुन".toByteArray()
        assertEquals("सुन", unsynchronizedLyrics(data))
        assertNull(unsynchronizedLyrics(byteArrayOf(0, 1)))
        assertNull(unsynchronizedLyrics(byteArrayOf(9, 0, 0, 0, 0)))
    }
}
