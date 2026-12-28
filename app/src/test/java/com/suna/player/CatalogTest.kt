package com.suna.player

import com.suna.player.data.*
import org.junit.Assert.*
import org.junit.Test

class CatalogTest {
    private val filter = Filters(false, 10, setOf("Voice"), true)
    private val sample = Media("content://one", "store:a:false", "Dawn.mp3", "Tunes", false, size = 400)
    @Test fun duplicateDetectionDoesNotRemoveDistinctFilesOrZeroSize() {
        val files = listOf(sample, sample.copy(uri = "b", source = "tree"), sample.copy(uri = "c", folder = "Other"),
            sample.copy(uri = "d", size = 0), sample.copy(uri = "e", size = 0))
        val lib = buildLibrary(files, emptyList(), filter)
        assertEquals(4, lib.items.size)
        assertEquals(3, lib.duplicateCandidates.size)
        assertEquals(5, buildLibrary(files, emptyList(), filter.copy(merge = false)).items.size)
    }

    @Test fun filtersRespectPathBoundariesAndUnknownDurations() {
        val files = listOf(sample, sample.copy(uri = "short", duration = 9999),
            sample.copy(uri = "voiced", folder = "Voices"), sample.copy(uri = "child", folder = "Voice/Calls"),
            sample.copy(uri = "dot", folder = ".secret"), sample.copy(uri = "hide"))
        val lib = buildLibrary(files, listOf(Mark("hide", hidden = true)), filter)
        assertEquals(listOf(sample.uri, "voiced"), lib.items.map { it.uri })
        assertEquals("hide", lib.hidden.single().uri)
    }

    @Test fun musicVideoOverrideWinsAndMetadataIsLocal() {
        val video = sample.copy(video = true, folder = "Music Videos")
        assertTrue(Item(video).musicVideo)
        val changed = Item(video, Mark(video.uri, musicVideo = false, title = "Evening"))
        assertFalse(changed.musicVideo)
        assertEquals("Evening", changed.title)
        assertEquals("Dawn", video.title)
    }
}
