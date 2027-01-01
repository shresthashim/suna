package com.suna.player

import com.suna.player.data.*
import org.junit.Assert.*
import org.junit.Test

class CatalogTest {
    @Test fun ownDownloadsNeverRevealOtherMediaStoreRowsAfterPermissionChanges() {
        val song = sample.copy(source = "store:external_primary:false", uri = "content://media/a/1")
        val video = song.copy(source = "store:external_primary:true", video = true, uri = "content://media/v/1")
        val tree = song.copy(source = "content://folder", uri = "content://folder/song")
        val allowed = Grants(setOf(song.source, video.source, tree.source), selectedAudio = setOf(song.uri))
        assertTrue(allowed.allows(song))
        assertFalse(allowed.allows(song.copy(uri = "content://media/a/2")))
        assertFalse(allowed.without(song.source).allows(song))
        assertFalse(allowed.copy(selectedAudio = emptySet()).allows(song))
        assertTrue(allowed.allows(video))
        assertTrue(allowed.allows(tree))
    }

    @Test fun grantsDistinguishWholeLibraryAndSelectedVideoAccess() {
        assertEquals(Access(true, true, false), accessForGrants(listOf(true)))
        assertFalse(accessForGrants(listOf(false)).any)
        assertEquals(Access(false, true, false), accessForGrants(listOf(false, true)))
        assertEquals(Access(true, false, true), accessForGrants(listOf(true, false, true)))
        assertEquals(Access(true, true, false), accessForGrants(listOf(true, true, true)))
    }

    @Test fun selectedAccessRestrictsOnlyMediaStoreVideos() {
        val video = sample.copy(source = "store:a:true", uri = "content://video/1", video = true)
        val tree = video.copy(source = "content://folder", uri = "content://folder/video")
        val scope = Grants(setOf(sample.source, video.source, tree.source), setOf(video.uri))
        assertTrue(scope.allows(sample))
        assertTrue(scope.allows(video))
        assertTrue(scope.allows(tree))
        assertFalse(scope.allows(video.copy(uri = "content://video/2")))
        assertFalse(scope.without(tree.source).allows(tree))
        assertFalse(Grants(emptySet()).allows(sample))
        assertFalse(scope.allows(sample.copy(source = "store:unmounted:false")))
        assertTrue(scope.copy(selectedVideos = null).allows(video.copy(uri = "content://video/2")))
    }

    @Test fun ejectOnlyMatchesTheRequestedDriveOnEachStorageApi() {
        val volume = "a75e-1207"
        val selected = "content://com.android.externalstorage.documents/tree/A75E-1207%3AMusic"
        val legacy = sample.copy(source = "store:external:false", folder = "/storage/A75E-1207/Music")
        assertTrue(sample.copy(source = "store:a75e-1207:true").onDrive(volume))
        assertTrue(sample.copy(source = selected).onDrive(volume))
        assertTrue(legacy.onDrive(volume))
        assertTrue(legacy.copy(folder = "/storage/A75E-1207").onDrive(volume))
        assertFalse(legacy.copy(folder = "/storage/A75E-12078/Music").onDrive(volume))
        assertFalse(legacy.copy(folder = "Music/A75E-1207").onDrive(volume))
        assertFalse(sample.copy(source = "store:external_primary:false").onDrive(volume))
        assertFalse(sample.copy(source = "store:b75e-1207:false").onDrive(volume))
        assertFalse(sample.copy(source = "content://other.documents/tree/A75E-1207%3A").onDrive(volume))
    }

    @Test fun folderGrantsSurviveDriveRemovalWithoutShowingOfflineTracks() {
        val root = "content://com.android.externalstorage.documents/tree/"
        val card = root + "A75E-1207%3AMusic"
        val usb = root + "A1B2C3D4-2026-45DE-A9BA-123456789ABC%3AMovies"
        val grants = setOf(card, usb, root + "primary%3AMusic", root + "home%3ADocuments",
            "content://other.documents/tree/A75E-1207%3AMusic")
        assertEquals(setOf(card, usb), disconnectedTrees(grants, emptySet()))
        assertEquals(setOf(usb), disconnectedTrees(grants, setOf("a75e-1207")))
        assertTrue(disconnectedTrees(grants, setOf("a75e-1207", "a1b2c3d4-2026-45de-a9ba-123456789abc")).isEmpty())
    }

    @Test fun playlistDocumentsNeverBecomeTracks() {
        assertNull(supportedType("Trail.m3u8", "audio/x-mpegurl"))
        assertNull(supportedType("Trail.M3U8", "audio/mp3"))
        assertNull(supportedType("Radio", "audio/x-scpls"))
        assertNull(supportedType("Trail", "application/vnd.apple.mpegurl"))
        assertEquals("audio/flac", supportedType("Radio.flac", "audio/flac"))
    }

    private val filter = Filters(false, 10, setOf("Voice"), true)
    private val sample = Media("content://one", "store:a:false", "Dawn.mp3", "Tunes", false, size = 400)
    @Test fun changingOneTitlePreservesOtherSearchEntries() {
        val files = listOf(sample, sample.copy(uri = "b", file = "Two.mp3"))
        val initial = buildLibrary(files, emptyList(), filter)
        val updated = buildLibrary(files, listOf(Mark("b", title = "Sunset")), filter, initial.byId)
        assertSame(initial.items.first(), updated.items.first())
        assertNotSame(initial.items.last(), updated.items.last())
        assertTrue("sunset" in updated.items.last().terms)
    }

    private val tree = "content://com.android.externalstorage.documents/tree/a%3ATunes"

    @Test fun overlappingAccessPreservesPlaylistIdsAndDoesNotHideAnotherVolume() {
        val selected = sample.copy(uri = "tree", source = tree)
        val elsewhere = sample.copy(uri = "other", folder = "Elsewhere")
        val drive = sample.copy(uri = "usb", source = "store:b:false")
        val otherProvider = sample.copy(uri = "other-provider", source = "content://files/tree/unknown")
        val rows = listOf(elsewhere, selected, drive, otherProvider, sample)
        val merged = buildLibrary(rows, emptyList(), filter)
        assertEquals(listOf("other", "usb", "other-provider", sample.uri), merged.items.map(Item::uri))
        assertEquals(selected, merged.byId["tree"]?.media)
        val customized = buildLibrary(rows, listOf(Mark("tree", favorite = true)), filter)
        assertEquals("tree", customized.items.single { it.mark.favorite }.uri)
        assertEquals(sample, customized.byId[sample.uri]?.media)
        assertEquals(4, customized.items.size)
    }

    @Test fun folderAccessAndLegacyMediaStoreIdentifyTheSameCardRecording() {
        val song = sample.copy(source = "store:external:false", folder = "/storage/FA42-380C/Tunes")
        val tree = sample.copy(uri = "doc", source = "content://com.android.externalstorage.documents/tree/FA42-380C%3ATunes")
        val other = song.copy(uri = "other", folder = "/storage/FA42-380D/Tunes")
        val files = listOf(song, tree, other)
        val merged = buildLibrary(files, emptyList(), filter)
        assertEquals(listOf(song.uri, other.uri), merged.items.map(Item::uri))
        assertEquals(tree, merged.byId["doc"]?.media)
        val hidden = buildLibrary(files, listOf(Mark("doc", hidden = true)), filter)
        assertEquals(listOf(other.uri), hidden.items.map(Item::uri))
        val unmerged = buildLibrary(files, emptyList(), filter.copy(merge = false))
        assertEquals(3, unmerged.items.size)
    }

    @Test fun hidingOneAccessPathHidesTheSameRecordingButLeavesOtherDrivesAndCopiesAlone() {
        val selected = sample.copy(uri = "folder", source = tree)
        val usb = sample.copy(uri = "usb", source = "store:b:false")
        val other = sample.copy(uri = "copy", folder = "Other")
        val files = listOf(sample, selected, usb, other)
        for (id in listOf(selected.uri, sample.uri)) {
            val marks = listOf(Mark(id, hidden = true))
            val library = buildLibrary(files, marks, filter)
            assertEquals(listOf(usb.uri, other.uri), library.items.map(Item::uri))
            assertEquals(setOf(usb.uri, other.uri), library.byId.keys)
            assertEquals(id, library.hidden.single().uri)
            val singleCopy = buildLibrary(listOf(sample, selected, other), marks, filter)
            assertTrue(singleCopy.duplicateCandidates.isEmpty())
            assertEquals(3, buildLibrary(files, marks, filter.copy(merge = false)).items.size)
            assertEquals(3, buildLibrary(files, emptyList(), filter).items.size)
        }
    }

    @Test fun duplicateDetectionDoesNotRemoveDistinctFilesOrZeroSize() {
        val files = listOf(sample, sample.copy(uri = "b", source = tree), sample.copy(uri = "c", folder = "Other"),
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
