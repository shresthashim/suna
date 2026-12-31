package com.suna.player

import com.suna.player.data.*
import com.suna.player.online.*
import org.junit.Assert.*
import org.junit.Test

class DiscoveryTest {
    private val song = checkNotNull(streamResult("xyz", "Green — Tide", "Sound records", "House", 91, "x".repeat(50)))

    @Test fun roomBookmarkHasNoProviderMetadataAndHydrationRetainsPersonalData() {
        val bookmark = checkNotNull(streamBookmark(song.item.uri))
        assertNull(streamBookmark("audius:abc?ext=1"))
        assertTrue(Item(bookmark).needsDetails)
        assertEquals("Audius track xyz", bookmark.title)
        assertEquals("", bookmark.genre)
        assertEquals(0L, bookmark.duration)
        val like = Mark(bookmark.uri, favorite = true, plays = 3)
        val library = buildLibrary(listOf(bookmark), listOf(like), Filters(false, 0, emptySet(), true, online = true))
        val refreshed = library.withDetails(mapOf(bookmark.uri to song))
        assertEquals("Tide", refreshed.streams.single().title)
        assertEquals("Green", refreshed.streams.single().artist)
        assertEquals("Audius · Sound records", refreshed.streams.single().album)
        assertEquals(like, refreshed.byId[bookmark.uri]?.mark)
        assertTrue(refreshed.items.isEmpty())
        assertTrue(library.streams.single().needsDetails)
    }

    @Test fun trustedLinksDiscardQueriesAndNeverUseAttackerChosenHosts() {
        val playlist = "/streamer/playlist/morning-123"
        val path = sharedPath("https://audius.co$playlist/?tracking=secret#token")!!
        assertEquals(playlist, path)
        val link = Discovery.Shared(path)
        assertTrue(link.isCollection)
        assertEquals(BASE + "playlists/by_permalink/streamer/morning-123?app_name=Suna", link.endpoint())
        assertTrue(Discovery.Shared("/streamer/song-1").endpoint().startsWith(BASE + "resolve?url=https%3A"))
        for (uri in listOf("http://audius.co/a/b", "https://audius.co@fake.example/a/b",
            "https://audius.co.bad.example/a/b", "https://audius.co/../a", "https://audius.co/a/%2F",
            "https://audius.co/a/folder/track", "content://audius.co/a/b")) assertNull(sharedPath(uri))
        assertEquals("xyz", resolvedTrack(BASE + "tracks/xyz?ignored"))
        assertNull(resolvedTrack("https://localhost/v1/tracks/xyz"))
        assertNull(resolvedTrack(BASE + "tracks/xyz/stream"))
    }

    @Test fun onlyPublicTrackPagesCanBeShared() {
        assertEquals("https://audius.co/artist/green-tide", shareSongUrl("/artist/green-tide"))
        listOf(null, "", "/../track", "/./track", "/user/track?key=abc", "/track/name#hash",
            "/artist/playlist/abc", "https://api.audius.co/v1/tracks/xyz/stream",
            "//host/track", "content://store/12").forEach { assertNull(shareSongUrl(it)) }
    }

    @Test fun accessUrlsContainOnlyKnownIds() {
        assertEquals(BASE + "tracks?id=a&id=b&app_name=Suna",
            detailsEndpoint(listOf("audius:a", "audius:b", "audius:a")))
        assertThrows(IllegalArgumentException::class.java) { detailsEndpoint(listOf("content://media/local")) }
        assertThrows(IllegalArgumentException::class.java) { detailsEndpoint(List(25) { "audius:x" }) }
        assertThrows(IllegalArgumentException::class.java) { downloadEndpoint("audius:../local") }
        assertThrows(IllegalArgumentException::class.java) { Discovery.Related("file:///tmp", "x").endpoint() }
        assertThrows(IllegalArgumentException::class.java) { Discovery.Artist("1?x=2", "x").endpoint() }
        assertThrows(IllegalArgumentException::class.java) { Discovery.Set("1?foo").endpoint() }
        assertTrue(Discovery.Search("music", Scope.Downloads).endpoint(24).contains("&is_downloadable=true&limit=24&offset=24"))
    }

    @Test fun duplicatePagesNeverDuplicateTracks() {
        val page = OnlinePage(listOf(song), more = true)
        assertEquals(listOf(song), page.append(page).songs)
        assertFalse(page.append(OnlinePage()).more)
    }
}
