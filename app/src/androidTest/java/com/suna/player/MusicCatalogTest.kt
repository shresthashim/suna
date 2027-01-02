package com.suna.player

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.online.*
import com.suna.player.playback.playable
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class MusicCatalogTest {
    private val id = "ab-CD67_890"
    private val second = "C-123456789"
    private val channel = "UC" + "d".repeat(22)
    private fun node(name: String, value: Any) = JSONObject().put(name, value)
    private fun text(label: String) = node("runs", JSONArray().put(node("text", label)))
    private fun item(id: String, vararg columns: String): JSONObject {
        val fields = JSONArray()
        columns.forEach { fields.put(node("musicResponsiveListItemFlexColumnRenderer", node("text", text(it)))) }
        return node("playlistItemData", node("videoId", id)).put("flexColumns", fields)
            .put("menu", node("browseEndpoint", node("browseId", channel)))
    }
    private fun page(vararg values: JSONObject): JSONObject {
        val rows = JSONArray()
        values.forEach { rows.put(node("musicResponsiveListItemRenderer", it)) }
        val more = node("nextContinuationData", node("continuation", "next"))
        val shelf = node("contents", rows).put("continuations", JSONArray().put(more))
        return node("contents", node("musicShelfRenderer", shelf))
    }

    @Test fun parsesSongsWithProviderIdsAndDropsPrivateAndMalformedRows() {
        val song = item(id, "साँझ", "Mira • Sunset • 3:19", "12K plays")
        val grey = item(second, "Private", "A • B • 1:45")
            .put("musicItemRendererDisplayPolicy", "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT")
        val data = page(song, song, grey, item("invalid", "Other", "A • B • 1:20"),
            item(second, "Live", "A • Live"))
        val result = musicSongsPage(data, Scope.Songs)
        assertTrue(result.more)
        assertEquals("next", result.continuation)
        val hit = result.songs.single()
        assertEquals(channel, hit.uploader)
        assertEquals("youtube:$id", hit.item.uri)
        assertEquals("साँझ", hit.item.title)
        assertEquals("Mira", hit.item.artist)
        assertEquals("Sunset", hit.item.album)
        assertEquals(199_000L, hit.item.duration)
        assertFalse(hit.downloadable)
        val playback = hit.item.playable()
        assertEquals("youtube:$id", playback.mediaId)
        assertEquals(MimeTypes.APPLICATION_M3U8, playback.localConfiguration?.mimeType)
        assertEquals(playback.mediaId, playback.localConfiguration?.uri.toString())
        assertTrue(musicSongsPage(JSONObject(), Scope.Songs).songs.isEmpty())
    }

    @Test fun searchCursorsKeepTheWholeShelfAndBothContinuationLayouts() {
        val rows = Array(30) { index -> item(index.toString().padStart(11, '0'), "Track $index", "Mira • 3:12") }
        val first = musicSongsPage(page(*rows), Scope.Songs)
        assertEquals(30, first.songs.size)
        val items = JSONArray().put(node("musicResponsiveListItemRenderer", item(second, "Rain", "Mira • 3:07")))
            .put(node("continuationItemRenderer", node("continuationCommand", node("token", "after"))))
        val appended = musicSongsPage(node("appendContinuationItemsAction", node("continuationItems", items)), Scope.Songs)
        assertEquals("after", appended.continuation)
        assertEquals("Rain", appended.songs.single().item.title)
        assertEquals(31, first.append(appended).songs.size)
    }

    @Test fun distinctAlbumsArtistsAndPlaylistsUseOnlyValidatedBrowseIds() {
        fun link(value: String) = item("", "Echo", "Independent")
            .put("navigationEndpoint", node("browseEndpoint", node("browseId", value)))
        val bad = link("https://untrusted.invalid/song")
        val artist = musicSongsPage(page(bad, link(channel)), Scope.Artists).lists.single()
        assertTrue(artist.artist)
        val album = musicSongsPage(page(link("MPREalbum_1234"), bad), Scope.Albums).lists.single()
        assertTrue(album.album)
        val rows = page(link("VLPL12345678"), link("VLPL12345678"), bad)
        assertEquals("VLPL12345678", musicSongsPage(rows, Scope.Playlists).lists.single().id)
    }

    @Test fun albumFallbackAndPlaylistOrderSurviveADeletedRecording() {
        val header = node("title", text("South")).put("straplineTextOne", text("Mira"))
            .put("secondSubtitle", text("1M views • 4 songs • 5 minutes"))
        val data = page(item(second, "Track two", "", "3K plays", "1:30"),
            item(id, "Track one", "Mira", "1:50"), item(second, "Duplicate", "", "1:30"),
            item("", "Deleted", "", "2:30")).put("musicResponsiveHeaderRenderer", header)
        val result = musicListPage(data, "MPREalbum_1234")
        assertEquals(4, result.selected?.size)
        assertEquals(listOf("youtube:$second", "youtube:$id"), result.songs.map { it.item.uri })
        assertEquals("Mira", result.songs.first().item.artist)
        assertEquals("South", result.songs.first().item.album)
        assertThrows(CatalogError::class.java) { musicListPage(JSONObject(), "VLPL12345678") }
    }

    @Test fun radioSkipsUnavailableAndReplayedDuplicates() {
        fun panel(video: String, playable: Boolean): JSONObject {
            val entry = node("videoId", video).put("title", text("First"))
                .put("shortBylineText", text("Mira")).put("lengthText", text("2:35"))
            if (!playable) entry.put("unplayableText", text("Unavailable"))
            return node("playlistPanelVideoRenderer", entry)
        }
        val result = musicQueue(node("queueDatas",
            JSONArray().put(panel(id, true)).put(panel(second, false)).put(panel(id, true))))
        assertEquals("youtube:$id", result.single().item.uri)
    }

    @Test fun disabledServicesRejectCatalogAudioAndCoverRequests() {
        val service = MusicServices({ error("Unexpected staging file") }) { false }
        for (provider in Provider.entries) {
            assertThrows(IOException::class.java) {
                runBlocking { service.discover(Discovery.Search("Title", Scope.Songs, provider)) }
            }
        }
        assertThrows(IOException::class.java) { runBlocking { service.cover("youtube:$id") } }
        assertThrows(IOException::class.java) { runBlocking { service.details(listOf("youtube:$id")) } }
        assertThrows(IOException::class.java) { service.playback.read("youtube:$id") }
        assertThrows(IOException::class.java) { service.playback.read("sunapart://music/$id/2.aac") }
        service.clear()
    }
}
