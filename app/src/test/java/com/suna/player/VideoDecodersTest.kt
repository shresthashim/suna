package com.suna.player

import com.suna.player.playback.VideoDecoders
import org.junit.Assert.*
import org.junit.Test

class VideoDecodersTest {
    private val codecs = VideoDecoders()
    private val avc = "video/avc"
    private val candidates = listOf("first", "second", "third")

    @Test fun skipOneFailedDecoderWithoutReorderingTheRest() {
        assertSame(candidates, codecs.select(avc, candidates) { it })
        assertTrue(codecs.exclude(avc, "first"))
        assertEquals(listOf("second", "third"), codecs.select(avc, candidates) { it })
        assertFalse(codecs.exclude(avc, "second"))
        assertSame(candidates, codecs.select("video/hevc", candidates) { it })
        codecs.nextItem()
        assertSame(candidates, codecs.select(avc, candidates) { it })
        assertTrue(codecs.exclude(avc, "second"))
        assertEquals(listOf("first", "third"), codecs.select(avc, candidates) { it })
    }

    @Test fun unknownOrSingleDecoderDoesNotRetry() {
        assertFalse(codecs.exclude(avc, "absent"))
        codecs.select(avc, listOf("only", "only")) { it }
        assertFalse(codecs.exclude(avc, "only"))
        codecs.select(avc, candidates) { it }
        assertFalse(codecs.exclude(avc, "absent"))
    }

    @Test fun doNotSuppressTheOnlyRemainingDecoderWhenCapabilitiesChange() {
        codecs.select(avc, candidates) { it }
        assertTrue(codecs.exclude(avc, "first"))
        val last = listOf("first")
        assertSame(last, codecs.select(avc, last) { it })
        assertFalse(codecs.exclude(avc, "first"))
    }
}
