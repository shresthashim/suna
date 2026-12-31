package com.suna.player

import com.suna.player.data.*
import org.junit.Assert.*
import org.junit.Test

class TransferTest {
    private val song = Item(Media("content://test/1", "tree", "Suna.mp3", "Folder", false))
    private val video = Item(Media("content://test/2", "tree", "Live.mp4", "Videos", true))
    private val items = listOf(song, video)

    @Test fun reviewPreservesOrderAndCountsEachReasonOnce() {
        val alt = Item(song.media.copy(folder = "Other", uri = "content://test/3"))
        val available = items + alt
        val file = "Suna.mp3\nLive.mp4\nLive.mp4\nMissing.mp3\nhttps://example.org/Suna.mp3?private=1"
        val plan = reviewPlaylist("Evening.m3u8", file, available)
        val byId = available.associateBy(Item::uri)
        val preview = plan.resolve(emptyMap(), byId)
        assertEquals("Evening", plan.name)
        assertEquals(listOf(video), preview.ready)
        assertEquals(listOf(ImportStatus.Ambiguous, ImportStatus.Ready, ImportStatus.Duplicate,
            ImportStatus.Missing, ImportStatus.External), preview.results.map { it.status })
        assertFalse(preview.results.last().line.label.contains("private"))
        assertEquals(listOf(alt, video), plan.resolve(mapOf(0 to alt.uri), byId).ready)
        assertEquals(listOf(video), plan.resolve(mapOf(0 to alt.uri), byId - alt.uri).ready)
        assertEquals(listOf(song), plan.resolve(mapOf(0 to song.uri, 1 to "", 2 to ""), byId).ready)
    }

    @Test fun csvColumnsQuotesAndUnicodeMatchOnlyTheLocalIndex() {
        val track = Item(song.media.copy(title = "साँझ, \"Cloud\"", artist = "Lila"))
        val remote = streamResult("test", track.title, track.artist, "Pop", 200, null)!!.item
        val text = "\uFEFFTrack URI,Track Name,Artist Name(s),Note\r\n" +
            "ignored,\"साँझ, \"\"Cloud\"\"\",Lila,\"long\nnote\"\r\nignored,Other,Lila,"
        val plan = reviewPlaylist("Imported.csv", text, listOf(track, remote))
        assertEquals(2, plan.lines.size)
        assertEquals(listOf(track), plan.lines.first().options)
        assertTrue(plan.lines.last().options.isEmpty())
        assertThrows(IllegalArgumentException::class.java) { reviewPlaylist("invalid.csv", "no,artist\nx,y", items) }
    }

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
