package com.suna.player

import com.suna.player.data.Media
import com.suna.player.data.cardReconnections
import org.junit.Assert.*
import org.junit.Test

class CardFilesTest {
    private val old = Media("old", "store:external:false", "A.flac", "/storage/FA42-380C/Music",
        false, size = 4032, modified = 1500, duration = 8000, available = false)
    private val current = old.copy(uri = "new", added = 2500, available = true)

    @Test fun freshIdsMayMatchOnLegacyAndPerVolumeCollections() {
        val expected = mapOf("old" to "new")
        assertEquals(expected, cardReconnections(listOf(old), listOf(current)))
        val video = old.copy(source = "store:fac0-11ac:true", folder = "Videos", video = true)
        val mounted = video.copy(uri = "new", available = true)
        assertEquals(expected, cardReconnections(listOf(video), listOf(mounted)))
        assertTrue(cardReconnections(listOf(video), listOf(mounted.copy(source = "store:fac0-11ad:true"))).isEmpty())
    }

    @Test fun anotherCardPathOrEditNeverInheritsTheSavedFile() {
        for (different in listOf(
            current.copy(folder = "/storage/FA42-380D/Music"),
            current.copy(folder = "/storage/FA42-380C/Books"),
            current.copy(file = "a.flac"), current.copy(size = 4033),
            current.copy(modified = 1501), current.copy(duration = 7999),
            current.copy(video = true), current.copy(uri = old.uri),
        )) {
            assertTrue(cardReconnections(listOf(old), listOf(different)).isEmpty())
        }
    }

    @Test fun incompleteRowsPrimaryStorageAndDocumentTreesAreIneligible() {
        for (file in listOf(
            old.copy(file = ""), old.copy(size = 0), old.copy(duration = 0), old.copy(modified = 0),
            old.copy(folder = "Music"), old.copy(folder = "/storage/emulated/0/Music"),
            old.copy(source = "store:external_primary:false"), old.copy(source = "store:phone:false"),
            old.copy(source = "content://com.android.externalstorage.documents/tree/FA42-380C%3AMusic"),
        )) {
            val next = file.copy(uri = "new", available = true)
            assertTrue(cardReconnections(listOf(file), listOf(next)).isEmpty())
        }
    }

    @Test fun ambiguityOrExistingStateOnEitherSidePreventsRelinking() {
        val twin = current.copy(uri = "twin")
        assertTrue(cardReconnections(listOf(old, current), listOf(current)).isEmpty())
        assertTrue(cardReconnections(listOf(old, old.copy(uri = "other")), listOf(current)).isEmpty())
        assertTrue(cardReconnections(listOf(old), listOf(current, twin)).isEmpty())
        assertTrue(cardReconnections(listOf(old), listOf(twin, current)).isEmpty())
        assertTrue(cardReconnections(listOf(old.copy(available = true)), listOf(current)).isEmpty())
    }
}
