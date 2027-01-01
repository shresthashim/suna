package com.suna.player

import com.suna.player.domain.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MediaRulesTest {
    @Test fun audioFileSizesUseDecimalUnitsAndUnknownLengthIsExplicit() {
        assertEquals("Unknown size", fileSize(-1))
        assertEquals("Unknown size", fileSize(0))
        assertEquals("1.0 KB", fileSize(1_000))
        assertEquals("1.0 MB", fileSize(1_000_000))
        assertEquals("268.4 MB", fileSize(256L * 1024 * 1024))
        assertEquals("1.00 GB", fileSize(1_000_000_000))
    }

    @Test fun typoToleranceAcceptsOnlyASingleEditWithinTheWordSlice() {
        val target = "a sunset song"
        for (query in listOf("sunset", "snuset", "sunsets", "unset", "susset", "sunse")) {
            assertTrue(query, near(query, target, 2, 8))
        }
        for (query in listOf("sun", "sunny", "sunnestx", "ssunsee", "usnest", "moonset")) {
            assertFalse(query, near(query, target, 2, 8))
        }
        assertFalse(near("abc", "abc"))
        assertTrue(Query("सुन रात").matches(searchable("रात 🎧 सुन")))
        assertTrue(Query("Ⅱ ½").matches(searchable("Ⅱ • ½")))
        assertFalse(Query("sunsets").matches(""))
        assertEquals(1000, resumeAt(1000, 0))
        assertEquals(8000, resumeAt(8000, 10000))
        assertEquals(0, resumeAt(8001, 10000))
    }

    @Test fun musicVideoRequiresSomeEvidence() {
        assertFalse(likelyMusicVideo("VID_001.mov", "DCIM", 180_000, ""))
        assertFalse(likelyMusicVideo("notes.mp4", "Music", 100, ""))
        assertTrue(likelyMusicVideo("sky_OFFICIAL_VIDEO.mp4", "Download", 120_000, ""))
        assertTrue(likelyMusicVideo("ride.webm", "Movies/Music Videos/", 0, ""))
        assertTrue(likelyMusicVideo("Raga - Dawn.mov", "Download", 380_000, "Raga"))
    }

    @Test fun strictFolderSegments() {
        assertTrue(isHidden("Movie/.trash/", "a.avi"))
        assertTrue(isHidden("Music", ".song.mp3"))
        assertFalse(isHidden("My.Music/Remixes", "normal.mp3"))
    }

    @Test fun durationAndResumeBoundaries() {
        assertEquals("0:00", formatTime(-1))
        assertEquals("59:59", formatTime(3_599_999))
        assertEquals("1:00:05", formatTime(3_605_000))
        assertEquals("100:00:00", formatTime(360_000_000))
        assertEquals(0L, resumeAt(9999, 10000))
        assertEquals(0L, resumeAt(38_045, 38_000))
        assertEquals(8_000L, resumeAt(8_000, 10000))
        assertEquals(0L, resumeAt(-1, 0))
    }

    @Test fun searchNormalizesAndToleratesOneTypoPerTerm() {
        val entry = searchable("Café Suna · Himalaya साँझ / valley.flac")
        listOf("cafe", "himalyaa", "himalya", "himalayaz", "himaLaya café", "valey", "साँझ", "flac").forEach {
            assertTrue(it, Query(it).matches(entry))
        }
        assertFalse(Query("ballet").matches(entry))
        assertFalse(Query("ab").matches(entry))
    }

    @Test fun artistRotationAvoidsAnImmediateRepeatAcrossRounds() {
        val tracks = listOf("a1", "b1", "c1", "b1", "a2", "c2")
        repeat(100) { seed ->
            val order = smartShuffle(tracks, Random(seed)) { it.take(1) }
            assertEquals(tracks.sorted(), order.sorted())
            assertFalse(order.zipWithNext().any { (a, b) -> a.first() == b.first() })
        }
        assertTrue(smartShuffle(emptyList<String>()) { it }.isEmpty())
    }

    @Test fun wordSlicesPreserveUnicodeAndKeepTyposInsideOneWord() {
        assertEquals("hello 120", searchable("   Hello._--120 /  "))
        assertEquals("साँझ 𐐨 cafe", searchable("साँझ 𐐀 Café 🎶"))
        assertEquals("", searchable("  !—. "))
        val entry = searchable("west mountains east")
        for (word in listOf("moutains", "mountaiins", "mountans", "mountanis", "mountains"))
            assertTrue(word, Query(word).matches(entry))
        assertFalse(Query("mountxxns").matches(entry))
        assertFalse(Query("stmoun").matches(entry))
    }

    @Test fun timestampsAndOffsetsPreservePlainLyrics() {
        val lines = parseLyrics("[ar:Test]\n[00:03.45][00:01.2]Dawn\n[00:02.125]River\n[offset:-100]\nEnd")
        assertEquals(listOf(1100L, 2025L, 3350L, null), lines.map { it.atMs })
        assertEquals(-1, lines.activeLyric(1000))
        assertEquals(1, lines.activeLyric(2025))
        assertEquals(2, lines.activeLyric(5000))
        assertEquals(-1, parseLyrics("plain").activeLyric(4000))
    }
}
