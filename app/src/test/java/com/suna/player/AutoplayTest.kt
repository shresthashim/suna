package com.suna.player

import com.suna.player.data.*
import com.suna.player.playback.*
import org.junit.Assert.*
import org.junit.Test

class AutoplayTest {
    private fun song(index: Int) = Item(Media("content://music/$index", "test", "song$index", "Music",
        false, artist = "Mira", duration = 120_000))
    private val first = song(1)
    private val next = song(2)
    private val youtube = youtubeResult("youtube0001", "Online", "Mira", "", 180, null)!!.item
    private val audius = streamResult("audius001", "Song", "Test", "R&B", 130, null)!!.item
    private val video = first.copy(media = first.media.copy(video = true), mark = first.mark.copy(musicVideo = false))

    @Test fun optInAndPlaybackModesGateAutomaticExtensions() {
        assertFalse(Options()[Pref.autoplay])
        val state = Transport(queue = listOf(first), playing = true)
        assertFalse(state.autoplayAllowed(false, true))
        assertTrue(state.autoplayAllowed(true, false))
        assertFalse(state.copy(queue = listOf(youtube)).autoplayAllowed(true, false))
        assertTrue(state.copy(queue = listOf(audius)).autoplayAllowed(true, true))
        assertFalse(state.copy(queue = listOf(video)).autoplayAllowed(true, true))
        assertTrue(state.copy(queue = listOf(video.copy(mark = video.mark.copy(musicVideo = true)))).autoplayAllowed(true, false))
        listOf(state.copy(loopA = 123L), state.copy(endOfTrack = true), state.copy(error = "I/O"),
            state.copy(repeat = 1), state.copy(repeat = 2), Transport()).forEach {
            assertFalse(it.autoplayAllowed(true, true))
        }
    }

    @Test fun onlyTheSeedsCatalogCanSupplyANextSong() {
        val related = youtubeResult("youtube0002", "Other", "Mira", "", 180, null)!!.item
        val long = youtubeResult("youtube0003", "Hour", "DJ", "", 3600, null)!!.item
        val songs = listOf(first, next, youtube, audius, long, related)
        assertEquals(next, nextSong(first, songs, emptyList()))
        assertEquals(related, nextSong(youtube, songs, emptyList()))
        assertNull(nextSong(audius, songs, emptyList()))
        assertNull(nextSong(video, songs, emptyList()))
        assertNull(nextSong(first, listOf(first, video, next.copy(mark = next.mark.copy(hidden = true)),
            next.copy(media = next.media.copy(available = false))), emptyList()))
    }

    @Test fun excludesRecentTracksAndRecyclesTheOldestWhenASmallLibraryRunsOut() {
        val third = song(3)
        val queue = listOf(first, next, third)
        assertEquals(third, nextSong(first, queue, listOf(next.uri, first.uri)))
        assertEquals(next, nextSong(first, queue, listOf(third.uri, next.uri, third.uri, first.uri)))
        assertEquals(next, nextSong(first, listOf(first, next), listOf(next.uri, first.uri)))
        assertNull(nextSong(first, listOf(first.copy()), emptyList()))
    }

    @Test fun recencyFollowsActualPlayOrderAndStaysBounded() {
        val tracks = (0 until 2000).map(::song)
        val shuffled = Transport(queue = tracks, order = tracks.indices.reversed().toList())
        assertEquals(tracks.take(AUTOPLAY_HISTORY).reversed().map(Item::uri), shuffled.recentSongs())
        assertEquals(tracks.takeLast(AUTOPLAY_HISTORY).map(Item::uri), shuffled.copy(order = emptyList()).recentSongs())
    }
}
