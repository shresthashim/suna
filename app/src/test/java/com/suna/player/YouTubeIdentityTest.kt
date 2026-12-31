package com.suna.player

import com.suna.player.data.*
import com.suna.player.online.*
import org.junit.Assert.*
import org.junit.Test

class YouTubeIdentityTest {
    private val id = "a3X-yz0_Q7a"
    private val uri = "youtube:$id"

    @Test fun providerIdentityNeverBecomesAnAudiusEndpoint() {
        val saved = checkNotNull(streamBookmark(uri))
        assertTrue(saved.online)
        assertEquals(Provider.YouTube, Item(saved).provider)
        assertTrue(Item(saved).needsDetails)
        assertFalse(saved.copy(source = AUDIUS).online)
        assertFalse(saved.copy(video = true).online)
        assertNull(trackId(uri))
        assertNull(streamEndpoint(uri, true))
        assertTrue(runCatching { downloadEndpoint(uri) }.isFailure)
        assertTrue(runCatching { detailsEndpoint(listOf("audius:Y", uri)) }.isFailure)
        assertTrue(runCatching { Discovery.Related(uri, "Song").endpoint() }.isFailure)
        val song = checkNotNull(youtubeResult(id, "  साँझ ", "माया", "Nepal", 300L, null))
        assertEquals(uri, song.item.uri)
        assertEquals("साँझ", song.item.title)
        assertEquals("YouTube Music · माया", song.item.credit)
        assertEquals(300_000L, song.item.duration)
        assertFalse(song.downloadable)
        assertNull(song.permalink)
        assertFalse(song.item.needsDetails)
        assertNull(youtubeResult(id, "Song", "", "", 0L, null))
    }

    @Test fun musicLinksAreReducedToPublicIdentifiers() {
        for (input in listOf("music.youtube.com/watch?v=$id&si=abc#test",
            "www.youtube.com/watch?feature=share&v=$id&list=PL0123456789",
            "youtu.be/$id?t=20", "youtube.com/shorts/$id", "m.youtube.com/watch?v=$id")) {
            assertEquals(Discovery.Shared(id, Provider.YouTube), musicLink("https://$input"))
        }
        assertEquals("https://music.youtube.com/watch?v=$id", musicUrl(uri))
        assertEquals(Discovery.Set("VLPL_0123456789", Provider.YouTube),
            musicLink("https://music.youtube.com/playlist?list=PL_0123456789&si=abc"))
        assertNull(musicUrl("audius:$id"))
        for (bad in listOf("http://youtu.be/$id", "https://youtu.be.evil.example/$id",
            "https://youtube.com:8443/watch?v=$id", "https://example.org@youtube.com/watch?v=$id",
            "https://music.youtube.com/watch?v=$id&v=$id", "https://youtube.com/watch?v=%2F12345678",
            "https://youtu.be/$id/another", "https://youtube.com/playlist?list=../../../test")) {
            assertNull(bad, musicLink(bad))
        }
    }

    @Test fun artworkRetainsOnlyAnOpaqueIdAndNeverAnArbitraryOrigin() {
        val token = "cdb_ib2-32A0PkZTS7Sm"
        val origin = "https://yt3.googleusercontent.com/"
        val key = checkNotNull(squareCoverKey(origin + token + "=w150-h150"))
        assertEquals("ytart:$token", key)
        assertEquals(origin + token + "=w544-h544-l90-rj", youtubeCoverUrl(key))
        assertEquals("https://i.ytimg.com/vi/$id/mqdefault.jpg", youtubeCoverUrl(uri))
        for (url in listOf("https://example.com/$token=w150", origin + token + "=w150?secret",
            origin + "../$token=w150", origin + "short=w100", origin + token + "=w12/other")) {
            assertNull(squareCoverKey(url))
            assertNull(youtubeCoverUrl(url))
        }
        assertNull(youtubeCoverUrl("audius:A"))
        assertNull(youtubeCoverUrl("ytart:$token/track"))
    }

    @Test fun malformedReferencesCannotEnterAPlaylist() {
        for (bad in listOf("youtube:", "youtube:a", "youtube:$id?x=1", "youtube:$id/", "youtube:$id\n",
            "youtube://$id", "youtube:../$id", "youtube:$id!", "https://youtube.com/watch?v=$id")) {
            assertNull(bad, streamBookmark(bad))
            assertFalse(isStreamUri(bad))
        }
        assertEquals(Provider.Audius, Discovery.Related("audius:A", "Song").provider)
        assertFalse(Scope.Downloads in Provider.YouTube.categories)
        assertFalse(Scope.Videos in Provider.Audius.categories)
        assertTrue(runCatching { Discovery.Search("A", Scope.Albums).endpoint() }.isFailure)
    }
}
