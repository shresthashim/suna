package com.suna.player

import com.suna.player.data.*
import org.junit.Assert.*
import org.junit.Test

class TransferTest {
    private val song = Item(Media("content://test/1", "tree", "Suna.mp3", "Folder", false))
    private val video = Item(Media("content://test/2", "tree", "Live.mp4", "Videos", true))
    private val items = listOf(song, video)

    @Test fun mixedPlaylistRoundTripsWithLocalPaths() {
        assertEquals(items, parsePlaylist(m3u(items), items))
        assertEquals(items, parsePlaylist("#EXTM3U\nfile:///storage/emulated/0/Folder/Suna.mp3\nLive.mp4\n", items))
    }
    @Test fun remoteOrUnknownEntriesNeverResolve() {
        assertTrue(parsePlaylist("https://example.org/Suna.mp3\ncontent://foreign/Live.mp4", items).isEmpty())
    }
    @Test fun identicalPathsOnDifferentVolumesRemainAmbiguous() {
        val dup = Item(song.media.copy(source = "sd", uri = "content://test/3"))
        assertTrue(parsePlaylist("Folder/Suna.mp3", items + dup).isEmpty())
        assertEquals(listOf(song), parsePlaylist(song.uri, items + dup))
    }

    @Test fun ambiguousFileNamesAreNotGuessed() {
        val dup = Item(song.media.copy(folder = "Music", uri = "content://test/3"))
        assertEquals(listOf(dup), parsePlaylist("Suna.mp3\nMusic/Suna.mp3", items + dup))
    }
}
