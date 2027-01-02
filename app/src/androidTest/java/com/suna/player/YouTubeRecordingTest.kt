package com.suna.player

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.youtubeId
import com.suna.player.online.*
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YouTubeRecordingTest {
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

    @Test fun onlyFullLengthDefaultAudioIsOfferedAndNoAddressesReachTheUi() = runBlocking {
        val primary = player(
            format(48000), format(129000), format(256000).put("audioTrack", JSONObject().put("audioIsDefault", false)),
            format(212000).put("isDrc", true), format(320000).put("width", 120),
            format(320000).put("url", "https://bad.example/videoplayback?id=test"),
            format(320000).put("approxDurationMs", 9000), format(320000).put("drmFamilies", JSONArray()),
        )
        val audio = YouTubeAudio({ primary }, Http { true }) { true }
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
        val audio = YouTubeAudio({ response }, Http { true }) { true }
        val file = audio.inspect(uri)
        assertEquals(64000, file.bitrate)
        assertEquals(MAX_ORIGINAL, file.bytes)
        response = player(large)
        assertTrue(runCatching { audio.inspect(uri) }.exceptionOrNull() is OriginalTooLarge)
    }

    @Test fun anAdvertisedPlaylistNeedsNoProbeForDirectFilesAndCannotChangeTheRecording() = runBlocking {
        val response = player(format(128000))
        val streams = response.getJSONObject("streamingData")
        val client = YouTubeAudio({ response }, Http({ true }) { error("Unexpected request") }) { true }
        streams.put("hlsManifestUrl", "https://outside.example/api/manifest/hls_playlist/id/test")
        assertEquals(listOf(OriginalType.M4a), client.inspect(uri).choices.map { it.type })
        streams.put("hlsManifestUrl", "https://manifest.googlevideo.com/api/manifest/hls_playlist/id/test")
        val offer = client.inspect(uri)
        assertEquals(OriginalType.M4a, offer.type)
        assertEquals(listOf(OriginalType.M4a, OriginalType.Aac), offer.choices.map { it.type })
        val file = offer.choose(offer.choices.last())
        assertEquals("Mira - Amber light.aac", file.filename)
        assertFalse(file.toString().contains("googlevideo"))
        track.put("videoId", "otherSong01")
        val failure = runCatching { client.save(file, { error("Unexpected save") }) {} }.exceptionOrNull()
        assertTrue(failure is UnavailableMusic)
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
        val client = YouTubeAudio({ response }, http) { true }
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

    @Test fun aTransientSegmentFailureRetainsFreshPlaylistsUntilAccessIsDenied() {
        val fixture = AudioFixture(withPlaylist = true)
        val player = fixture.playback
        val part = "sunapart://music/${fixture.id}/0.aac"
        player.read(fixture.uri)
        assertEquals(2, fixture.manifests.get())
        fixture.segmentStatus = 503
        assertThrows(java.io.IOException::class.java) { player.read(part) }
        fixture.segmentStatus = 200
        assertArrayEquals(fixture.adts, player.read(part))
        assertEquals(1, fixture.players)
        assertEquals(2, fixture.manifests.get())
        fixture.segmentStatus = 403
        assertThrows(UnavailableMusic::class.java) { player.read(part) }
        assertEquals(3, fixture.segments.get())
        fixture.segmentStatus = 200
        player.read(fixture.uri)
        assertEquals(2, fixture.players)
        fixture.enabled = false
        player.clear()
        assertThrows(java.io.IOException::class.java) { player.read(part) }
        assertEquals(3, fixture.segments.get())
    }

    @Test fun playlistMustStillBeFinitePublicAndCompleteBeforeOpeningTheFile() = runBlocking {
        val source = AudioFixture(withPlaylist = true)
        val offer = source.client.inspect(source.uri)
        val file = offer.choose(offer.choices.single { it.type == OriginalType.Aac })
        val valid = source.mediaList
        for (bad in listOf(
            valid.substringBefore("#EXT-X-ENDLIST"),
            valid.replace("#EXTINF:", "#EXT-X-KEY:METHOD=AES-128\n#EXTINF:"),
            valid.replace("media.googlevideo.com", "wrong.example"),
            valid.replace("2.438,", "12.0,").replace("DURATION:3", "DURATION:12"),
        )) {
            source.mediaList = bad
            val error = runCatching { source.client.save(file, { error("Unexpected file") }) {} }.exceptionOrNull()
            assertTrue(error is UnavailableMusic)
        }
        assertEquals(0, source.segments.get())
        assertEquals(0, source.opens)
    }

    @Test fun offlineLocalLivePrivateAndMismatchedRecordingsNeverReachTheTransfer() = runBlocking {
        var enabled = false
        var calls = 0
        var response = player(format(128000))
        val client = YouTubeAudio({ calls++; response }, Http { enabled }) { enabled }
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
