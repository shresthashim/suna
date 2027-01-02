package com.suna.player

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.Pref
import com.suna.player.design.Artwork
import com.suna.player.online.Audius
import com.suna.player.online.ProviderLyrics
import com.suna.player.online.parseResults
import com.suna.player.online.parsePage
import com.suna.player.online.Discovery
import com.suna.player.online.Scope
import com.suna.player.online.CatalogError
import com.suna.player.playback.resolveSource
import com.suna.player.playback.playable
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class OnlineTest {
    @Test fun savedArtworkSurvivesMemoryPressureWithoutOpeningTheNetworkAndClearsOnOptOut() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Suna>()
        val previous = app.settings.read()[Pref.online]
        val item = com.suna.player.data.youtubeResult("savedCover1", "Test", "Artist", "", 80, null)!!.item
        val image = android.graphics.Bitmap.createBitmap(640, 640, android.graphics.Bitmap.Config.ARGB_8888)
        image.eraseColor(android.graphics.Color.rgb(38, 60, 220))
        val bytes = java.io.ByteArrayOutputStream().apply {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        image.recycle()
        try {
            app.settings.set(Pref.online, true)
            withTimeout(5000) { app.settings.values.first { it?.get(Pref.online) == true } }
            app.covers.write(item.uri, bytes, 60_000L)
            Artwork.trim(hidden = true)
            val small = Artwork.get(app, item, null, 192)
            assertEquals(320, small.bitmap?.width)
            assertTrue(checkNotNull(small.tint).blue > .75f)
            Artwork.trim(hidden = true)
            val full = Artwork.get(app, item, null, 1024)
            assertEquals(640, full.bitmap?.width)
            assertEquals(small.tint, full.tint)
            app.settings.set(Pref.online, false)
            withTimeout(8_000) {
                while (app.onlineEnabled || app.covers.read(item.uri) != null) kotlinx.coroutines.delay(40)
            }
            assertNull(Artwork.get(app, item, null, 192).bitmap)
        } finally {
            app.settings.set(Pref.online, previous)
        }
    }


    @Test fun disablingOnlineMusicClearsLyricsAndRejectsLateResults() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Suna>()
        val catalog = app.catalog
        val initial = app.settings.read()[Pref.online]
        val previous = catalog.onlineLyrics.value
        suspend fun switchOnline(enabled: Boolean) {
            app.settings.set(Pref.online, enabled)
            withTimeout(10_000) { app.settings.values.first { it?.get(Pref.online) == enabled } }
        }

        // Supply a result directly. The test never contacts a provider.
        val result = ProviderLyrics("audius:example", "Test caption")
        try {
            switchOnline(true)
            catalog.setOnlineLyrics(result)
            assertEquals(result, catalog.onlineLyrics.value)
            switchOnline(false)
            withTimeout(10_000) { catalog.onlineLyrics.first { it == null } }
            catalog.setOnlineLyrics(result)
            assertNull(catalog.onlineLyrics.value)
        } finally {
            switchOnline(initial)
            catalog.setOnlineLyrics(previous)
        }
    }

    private fun entry(id: String) = JSONObject()
        .put("id", id).put("title", "Blue").put("duration", 90)
        .put("user", JSONObject().put("name", "Mira"))
        .put("is_streamable", true).put("is_stream_gated", false)
        .put("stream", JSONObject().put("url", "https://untrusted.invalid/"))
        .put("access", JSONObject().put("stream", true))

    @Test fun gatedHiddenAndMalformedResultsAreDiscarded() {
        val rows = JSONArray().put(entry("K8r")).put(entry("K8r")).put(JSONObject.NULL)
            .put(entry("a").put("is_stream_gated", true)).put(entry("b").put("is_streamable", false))
            .put(entry("c").put("access", JSONObject().put("stream", false)))
            .put(entry("d").put("access_authorities", JSONArray().put("required")))
            .put(entry("e").put("is_unlisted", true)).put(entry("f").put("is_delete", true))
            .put(entry("g").put("stream_conditions", JSONObject())).put(entry("a/../b"))
        val track = parseResults(JSONObject().put("data", rows).toString()).single().item
        assertEquals("audius:K8r", track.uri)
        assertEquals(track.uri, track.playable().localConfiguration?.uri.toString())
        assertEquals(90_000L, track.duration)
    }

    @Test fun downloadsNeedSeparatePublicAuthorization() {
        fun free(id: String) = entry(id).put("is_downloadable", true).put("is_download_gated", false)
            .put("access", JSONObject().put("stream", true).put("download", true))
        val rows = JSONArray().put(free("okay")).put(entry("stream"))
            .put(free("locked").put("is_download_gated", true))
            .put(free("follow").put("download_conditions", JSONObject().put("follow_user_id", 13)))
            .put(free("unknown").put("is_download_gated", JSONObject.NULL))
            .put(free("denied").put("access", JSONObject().put("stream", true).put("download", false)))
        val json = JSONObject().put("data", rows).toString()
        assertEquals(6, parseResults(json).size)
        val list = parsePage(Discovery.Search("test", Scope.Downloads), json).songs
        assertEquals("audius:okay", list.single().item.uri)
        assertTrue(list.single().downloadable)
    }

    @Test fun publicListsKeepOrderAndSkipPrivateAndDuplicateSongs() {
        val tracks = JSONArray().put(entry("b")).put(entry("a").put("is_private", true))
            .put(entry("c")).put(entry("b"))
        val list = JSONObject().put("id", "mix").put("playlist_name", "Blue")
            .put("track_count", 4).put("tracks", tracks).put("access", JSONObject().put("stream", true))
        val result = JSONObject().put("data", JSONArray().put(list))
        val page = parsePage(Discovery.Set("mix"), result.toString())
        assertEquals(4, page.selected?.size)
        assertEquals(listOf("audius:b", "audius:c"), page.songs.map { it.item.uri })
        list.put("is_private", true)
        assertTrue(parsePage(Discovery.Search("b", Scope.Playlists), result.toString()).lists.isEmpty())
        assertThrows(CatalogError::class.java) { parsePage(Discovery.Set("mix"), result.toString()) }
    }

    @Test fun onlyOptedInProviderIdsReachNetworkAndSeeksKeepTheirRange() {
        val local = DataSpec("content://media/external/audio/media/1".toUri())
        assertSame(local, resolveSource(local, false))
        assertSame(local, resolveSource(local, true))
        val request = DataSpec.Builder().setUri("audius:K8r").setPosition(1024).setLength(4096).build()
        assertThrows(IOException::class.java) { resolveSource(request, false) }
        val authorized = resolveSource(request, true)
        assertEquals("https://api.audius.co/v1/tracks/K8r/stream?app_name=Suna", authorized.uri.toString())
        assertEquals(1024L, authorized.position)
        assertEquals(4096L, authorized.length)
        for (url in listOf("https://untrusted.invalid/a", "http://example.org", "file:///data",
                "audius:a%2Fb", authorized.uri.toString())) {
            assertThrows(IOException::class.java) { resolveSource(DataSpec(url.toUri()), true) }
        }
    }

    @Test fun disabledSearchCannotLeaveTheDevice() {
        val client = Audius { false }
        assertThrows(IOException::class.java) { runBlocking { client.find("sample") } }
        assertThrows(IOException::class.java) { runBlocking { client.cover("a".repeat(32)) } }
    }
}
