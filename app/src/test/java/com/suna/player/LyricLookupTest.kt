package com.suna.player

import com.suna.player.data.Media
import com.suna.player.data.streamResult
import com.suna.player.online.lyricEndpoint
import com.suna.player.online.matchesRecording
import org.junit.Assert.*
import org.junit.Test

class LyricLookupTest {
    private val song = streamResult("online", "Tide & Sky", "Mira, Naresh", "Pop", 120, null)!!.item.media

    @Test fun localFilesAndRestoredBookmarksCannotBeQueried() {
        val local = Media("content://media/1", "local", "private", "local", false, "Tide", "Mira", duration = 120000)
        assertThrows(IllegalArgumentException::class.java) { lyricEndpoint(local) }
        assertThrows(IllegalArgumentException::class.java) { lyricEndpoint(song.copy(duration = 0)) }
        assertEquals("https://lrclib.net/api/search?track_name=Tide+%26+Sky&artist_name=Mira", lyricEndpoint(song))
    }

    @Test fun closeTimingAndWholeArtistNamesMatter() {
        assertTrue(matchesRecording(song, "Tide & Sky", "Naresh & Mira", 119.0))
        assertFalse(matchesRecording(song, "Tide & Sky", "Mirabelle", 119.0))
        assertFalse(matchesRecording(song, "Tide & Sky (Live)", "Mira", 120.0))
        assertFalse(matchesRecording(song, "Tide & Sky", "Mira", 125.0))
        assertFalse(matchesRecording(song, "Tide & Sky", "Mira", Double.NaN))
    }
}
