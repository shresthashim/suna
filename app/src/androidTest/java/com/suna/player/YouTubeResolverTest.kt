package com.suna.player

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.youtubeId
import com.suna.player.online.*
import com.suna.resolver.YouTubeResolver
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YouTubeResolverTest {
    private val id = "onlineSong1"
    private val uri = "youtube:$id"
    private val base = "https://media.googlevideo.com/videoplayback?item="
    private val track = JSONObject().put("videoId", id).put("lengthSeconds", "60").put("title", "Amber light")
        .put("author", "Mira")

    private fun format(rate: Int) = JSONObject().put("mimeType", "audio/mp4; codecs=\"mp4a.40.2\"")
        .put("url", base + rate).put("contentLength", "1000000").put("averageBitrate", rate)

    private fun player(vararg formats: JSONObject) = JSONObject()
        .put("playabilityStatus", JSONObject().put("status", "OK"))
        .put("videoDetails", track)
        .put("streamingData", JSONObject().put("adaptiveFormats", JSONArray(formats.toList())))

    private fun backup() = JSONObject().put("id", id).put("seconds", 60).put("title", "Amber light")
        .put("formats", JSONArray().put(JSONObject().put("kind", "m4a").put("url", base + "backup")
            .put("bytes", 1000000).put("bitrate", 120000)))

    @Test fun bundledResolverStartsOnlyOnDemandAndRejectsUntrustedInputs() = runBlocking {
        var enabled = false
        val resolver = YouTubeResolver(ApplicationProvider.getApplicationContext<Suna>()) { enabled }
        assertNull(resolver.version())
        assertNull(resolver.audio(id))
        assertNull(resolver.search("Amber light"))
        enabled = true
        assertTrue(runCatching { resolver.audio("https://example.org/") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { resolver.search("a\nb") }.exceptionOrNull() is IllegalArgumentException)
        assertEquals("2026.12.12", resolver.version())
        resolver.clear()
    }

    @Test fun onlyFullLengthDefaultAudioIsOfferedAndNoAddressesReachTheUi() = runBlocking {
        val primary = player(
            format(48000), format(129000), format(256000).put("audioTrack", JSONObject().put("audioIsDefault", false)),
            format(212000).put("isDrc", true), format(320000).put("width", 120),
            format(320000).put("url", "https://bad.example/videoplayback?id=test"),
            format(320000).put("approxDurationMs", 9000), format(320000).put("drmFamilies", JSONArray()),
        )
        val audio = YouTubeAudio({ primary }, { error("Unexpected fallback") }, Http { true }) { true }
        val file = audio.inspect(uri)
        assertEquals(OriginalType.M4a, file.type)
        assertEquals(129000, file.bitrate)
        assertEquals(1000000L, file.bytes)
        assertEquals("Mira - Amber light.m4a", file.filename)
        assertEquals(id, youtubeId(file.track.item.uri))
        assertFalse(file.toString().contains("googlevideo"))
    }

    @Test fun longSongsKeepTheBestFormatThatFitsTheDownloadLimit() = runBlocking {
        val large = format(129000).put("contentLength", MAX_ORIGINAL + 1)
        val smaller = format(64000).put("contentLength", MAX_ORIGINAL)
        var response = player(large, smaller, format(48000))
        val audio = YouTubeAudio({ response }, { error("Unexpected fallback") }, Http { true }) { true }
        val file = audio.inspect(uri)
        assertEquals(64000, file.bitrate)
        assertEquals(MAX_ORIGINAL, file.bytes)
        response = player(large)
        assertTrue(runCatching { audio.inspect(uri) }.exceptionOrNull() is OriginalTooLarge)
    }

    @Test fun fallbackCanOnlyResolveTheSameRecordingAfterATechnicalFailure() = runBlocking {
        val queried = mutableListOf<String>()
        var response = backup()
        val audio = YouTubeAudio({ throw IOException() }, {
            queried.add(it)
            response.toString()
        }, Http { true }) { true }
        assertEquals(120000, audio.inspect(uri).bitrate)
        response = backup().put("id", "otherSong01")
        assertTrue(runCatching { audio.inspect(uri) }.exceptionOrNull() is UnavailableMusic)
        assertEquals(listOf(id, id), queried)
        val rows = JSONArray().put(backup()).put(backup()).put(JSONObject().put("id", "invalid"))
        assertEquals(uri, backupSongs(rows.toString())?.songs?.single()?.item?.uri)
    }

    @Test fun saveFiniteAacAudioWhenTheProviderOffersOnlySegments() = runBlocking {
        val origin = "https://manifest.googlevideo.com/api/manifest/hls_playlist"
        val part = "https://media.googlevideo.com/videoplayback/id/song"
        val audio = audioSample("codecs/adts.aac")
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,DEFAULT=YES,GROUP-ID="234",URI="$origin/audio"
        """.trimIndent()
        val list = """
            #EXTM3U
            #EXT-X-TARGETDURATION:3
            #EXTINF:2.4,
            $part/0
            #EXTINF:2.4,
            $part/1
            #EXT-X-ENDLIST
        """.trimIndent()
        val reads = mutableListOf<String>()
        val http = Http({ true }) { url ->
            val address = url.toString()
            reads += address
            val playlist = "application/vnd.apple.mpegurl"
            when (address) {
                "$origin/master" -> AudioFixture.Response(url, 200, playlist, master.toByteArray())
                "$origin/audio" -> AudioFixture.Response(url, 200, playlist, list.toByteArray())
                "$part/0", "$part/1" -> AudioFixture.Response(url, 200, "audio/aac", audio)
                else -> error("Unexpected address")
            }
        }
        track.put("lengthSeconds", "5")
        val response = player().apply { getJSONObject("streamingData").put("hlsManifestUrl", "$origin/master") }
        val client = YouTubeAudio({ response }, { error("Unexpected retry") }, http) { true }
        val file = client.inspect(uri)
        assertEquals(OriginalType.Aac, file.type)
        assertEquals(listOf("$origin/master", "$origin/audio"), reads)
        val output = ByteArrayOutputStream()
        val sizes = mutableListOf<Long>()
        client.save(file, { copy -> copy(output) }) { sizes += it }
        assertEquals(listOf("$part/0", "$part/1"), reads.takeLast(2))
        assertEquals(listOf(audio.size.toLong(), 2L * audio.size), sizes)
        assertArrayEquals(audio + audio, output.toByteArray())
    }

    @Test fun offlineLocalLivePrivateAndMismatchedRecordingsNeverReachFallback() = runBlocking {
        var enabled = false
        var calls = 0
        var response = player(format(128000))
        val client = YouTubeAudio({ calls++; response }, { error("Unexpected fallback") }, Http { enabled }) { enabled }
        assertTrue(runCatching { client.inspect(uri) }.exceptionOrNull() is CatalogError)
        enabled = true
        assertTrue(runCatching { client.inspect("content://media/audio/1") }.exceptionOrNull() is DownloadUnavailable)
        assertEquals(0, calls)
        for (key in listOf("isLive", "isPrivate", "isUpcoming")) {
            track.put(key, true)
            assertTrue(runCatching { client.inspect(uri) }.exceptionOrNull() is UnavailableMusic)
            track.remove(key)
        }
        response = player(format(128000).put("licenseInfos", JSONArray()))
        assertTrue(runCatching { client.inspect(uri) }.exceptionOrNull() is UnavailableMusic)
        response = player(format(128000))
        track.put("videoId", "otherSong01")
        assertTrue(runCatching { client.inspect(uri) }.exceptionOrNull() is UnavailableMusic)
    }
}
