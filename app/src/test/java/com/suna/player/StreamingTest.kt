package com.suna.player

import com.suna.player.data.*
import com.suna.player.online.searchEndpoint
import org.junit.Assert.*
import org.junit.Test

class StreamingTest {
    private val result = checkNotNull(streamResult("ab34", "Ocean", "Mira", "Folk", 183, null))
    private val track = result.item
    private val local = Media("content://test/a", "test", "a.mp3", "Music", false)
    private val filters = Filters(false, 0, emptySet(), true)

    @Test fun aHeldQueueMayAddOnlyValidatedStreamReferencesAndOnlyToAnEnabledLibrary() {
        val ids = listOf(track.uri, "youtube:abcdefghijk", "youtube:abcdefghijk", local.uri,
            "file:///a", "https://example.org", "audius:../", "youtube:no")
        val known = listOf(track.media)
        val recovered = known.includingQueueStreams(ids.mapIndexed { i, uri -> QueueRow(i, uri) })
        assertEquals(listOf(track.uri, "youtube:abcdefghijk"), recovered.map(Media::uri))
        assertSame(track.media, recovered.first())
        assertTrue(buildLibrary(recovered, emptyList(), filters).byId.isEmpty())
        val enabled = buildLibrary(recovered, emptyList(), filters.copy(online = true))
        assertTrue(enabled.items.isEmpty())
        assertTrue(enabled.byId.getValue("youtube:abcdefghijk").needsDetails)
        val hidden = listOf(Mark("youtube:abcdefghijk", hidden = true))
        assertEquals(setOf(track.uri), buildLibrary(recovered, hidden, filters.copy(online = true)).byId.keys)
    }

    @Test fun onlineIsOptInAndOnlyProviderIdsConstructEndpoints() {
        assertFalse(Options()[Pref.online])
        assertNull(streamEndpoint(track.uri, false))
        assertEquals("https://api.audius.co/v1/tracks/ab34/stream?app_name=Suna", streamEndpoint(track.uri, true))
        for (bad in listOf("https://example.org/music", "file:///secret", "audius:", "audius:%2F",
                "audius:../x", "audius:x?url=y", "audius:x#host", "audius:x\n", "audius:" + "x".repeat(33))) {
            assertNull(streamEndpoint(bad, true))
        }
        assertFalse(local.copy(uri = "audius:ab34").online)
        assertFalse(track.media.copy(video = true).online)
    }

    @Test fun resultsContainStableIdentifiersAndBoundedLabels() {
        assertEquals(183_000, track.duration)
        assertEquals("audius:ab34", track.uri)
        assertTrue(track.online)
        assertEquals("Audius · Mira", track.credit)
        assertNull(streamResult("id", " ", "", "", 2, null))
        assertNull(streamResult("ab34", "Ocean", "Mira", "", Long.MAX_VALUE, null))
        val result = streamResult("ID", "a".repeat(600), "a\nb", "", 1, "https://elsewhere")!!
        assertEquals(200, result.item.title.length)
        assertEquals("a b", result.item.artist)
        assertNull(result.cover)
        assertNull(coverEndpoint("a".repeat(24) + "/../x"))
    }

    @Test fun searchTermsCannotChangeTheRequest() {
        val url = searchEndpoint(" माया &limit=2#x ")
        assertTrue(url.startsWith("https://api.audius.co/v1/tracks/search?query=%E0"))
        assertTrue(url.endsWith("+%26limit%3D2%23x&limit=24&app_name=Suna"))
        assertTrue(searchEndpoint(null).contains("trending?time=week"))
        assertThrows(IllegalArgumentException::class.java) { searchEndpoint(" ") }
    }

    @Test fun streamReferencesStayOutOfLocalShuffleAndSearch() {
        val files = listOf(local, track.media)
        val pinned = listOf(track.mark.copy(favorite = true))
        val enabled = buildLibrary(files, pinned, filters.copy(online = true))
        assertEquals(listOf(local.uri), enabled.items.map(Item::uri))
        assertTrue(enabled.streams.single().mark.favorite)
        assertEquals(listOf(local.uri), dailyMix(enabled.items).map(Item::uri))
        assertEquals(setOf(track.uri, local.uri), enabled.byId.keys)
        val disabled = buildLibrary(files, pinned, filters, enabled.byId)
        assertTrue(disabled.streams.isEmpty())
        assertEquals(setOf(local.uri), disabled.byId.keys)
        val playlist = Mix("both", "Both")
        val entries = listOf(Entry("both", track.uri, 0), Entry("both", local.uri, 1))
        assertEquals(listOf(track.uri, local.uri), enabled.quickMix("both", playlist, entries).tracks.map(Item::uri))
        assertEquals(listOf(local.uri), disabled.quickMix("both", playlist, entries).tracks.map(Item::uri))
    }
}
