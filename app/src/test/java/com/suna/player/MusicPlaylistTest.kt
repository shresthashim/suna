package com.suna.player

import com.suna.player.online.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class MusicPlaylistTest {
    @Test fun recordingRejectionsAreDistinctFromSessionAndServiceFailures() {
        checkPlayability("OK")
        fun issue(status: String?) = (runCatching {
            checkPlayability(status)
        }.exceptionOrNull() as UnavailableMusic).issue
        assertEquals(MusicIssue.Recording, issue("UNPLAYABLE"))
        assertEquals(MusicIssue.Recording, issue("LIVE_STREAM_OFFLINE"))
        assertEquals(MusicIssue.SignIn, issue("LOGIN_REQUIRED"))
        assertEquals(MusicIssue.SignIn, issue("AGE_CHECK_REQUIRED"))
        assertEquals(MusicIssue.Service, issue("ERROR"))
        assertEquals(MusicIssue.Service, issue(null))
    }

    private val id = "a01_b-xy2Za"
    private val origin = "https://manifest.googlevideo.com/api/manifest/hls_playlist/id/track"
    private val segment = "https://cdn.googlevideo.com/videoplayback/id/audio"
    private val vod = """
        #EXTM3U
        #EXT-X-VERSION:3
        #EXT-X-TARGETDURATION:7
        #EXT-X-PLAYLIST-TYPE:VOD
        #EXTINF:7.0,
        $segment/0
        #EXTINF:1.2,
        $segment/1
        #EXT-X-ENDLIST
    """.trimIndent()

    @Test fun wholeAndPartialDurationsUseSeconds() {
        assertEquals(219L, musicSeconds("3:39"))
        assertEquals(8_562L, musicSeconds("2:22:42"))
        assertEquals(1L, musicSeconds("0:01"))
        for (entry in listOf("live", "-1:02", "0:00", "6:75", "2:54:63", "1:3", "7:4:03", "1.5M plays", "2:03\n")) {
            assertNull(entry, musicSeconds(entry))
        }
    }

    @Test fun selectsDefaultFullRateAudioAndIgnoresOtherTracks() {
        val variants = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,DEFAULT=YES,GROUP-ID="233",URI="$origin/low"
            #EXT-X-MEDIA:URI="$origin/high",TYPE=AUDIO,GROUP-ID="234",NAME="Default",DEFAULT=YES
            #EXT-X-MEDIA:URI="$origin/other",TYPE=AUDIO,GROUP-ID="234",NAME="Other",DEFAULT=NO
            #EXT-X-STREAM-INF:BANDWIDTH=1234567
            $origin/video
        """.trimIndent()
        assertEquals("$origin/high", audioVariant(variants))
        for (bad in listOf(variants.replace("TYPE=AUDIO", "TYPE=VIDEO"),
            variants.replace("googlevideo.com", "evil.net"), variants + "\n#EXT-X-SESSION-KEY:METHOD=AES-128")) {
            assertThrows(IOException::class.java) { audioVariant(bad) }
        }
    }

    @Test fun media3OnlySeesTrackAndSegmentIds() {
        val list = audioPlaylist(id, vod, 8)
        val output = list.text.toString(Charsets.UTF_8)
        assertFalse(output.contains("https:"))
        assertEquals(listOf("$segment/0", "$segment/1"), list.segments)
        val parts = output.lines().mapNotNull(::segmentFrom)
        assertEquals(listOf(Segment(id, 0), Segment(id, 1)), parts)
        assertTrue(output.contains("#EXTINF:1.2,"))
        assertTrue(output.trimEnd().endsWith("#EXT-X-ENDLIST"))
        for (value in listOf("$segment/0", "sunapart://music/$id/-1.aac", "sunapart://music/$id/1.aac?url=a",
            "sunapart://music/$id/9.AAC", "sunapart://music/$id/999999.aac")) assertNull(segmentFrom(value))
    }

    @Test fun rejectLiveEncryptedTruncatedAndOffsitePlaylists() {
        val replacements = listOf(vod.replace("#EXT-X-ENDLIST", ""),
            vod.replace("#EXT-X-PLAYLIST-TYPE:VOD", "#EXT-X-KEY:METHOD=AES-128,URI=\"https://other.invalid/\""),
            vod.replace("#EXT-X-TARGETDURATION:7", "#EXT-X-MAP:URI=\"https://other.invalid/\""),
            vod.replace("#EXTINF:7.0", "#EXTINF:700000.0"), vod.replace("$segment/1", ""),
            vod.replace("cdn.googlevideo.com", "example.org"), vod.replace("https:", "http:"))
        for (bad in replacements) assertThrows(IOException::class.java) { audioPlaylist(id, bad, 8) }
        assertThrows(IOException::class.java) { audioPlaylist(id, vod, 300) }
    }

    @Test fun mediaAddressValidationIsIndependentOfTheDisplayName() {
        for (bad in listOf("http://cdn.googlevideo.com/videoplayback/id/song",
            "https://cdn.googlevideo.com.host.invalid/videoplayback/id/test",
            "https://malicious.invalid@cdn.googlevideo.com/videoplayback/id/song",
            "https://cdn.googlevideo.com:444/videoplayback/test",
            "$segment#x", "$segment/../../secret", "$segment/%2E%2e/other", "file:///mnt/file")) {
            assertThrows(IOException::class.java) { mediaAddress(bad, false) }
        }
        assertThrows(IOException::class.java) { mediaAddress(origin, false) }
        assertThrows(IOException::class.java) { mediaAddress(segment, true) }
    }
}
