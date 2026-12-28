package com.suna.player

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryTest {
    private lateinit var db: SunaDatabase
    private lateinit var dao: LibraryDao
    private val file = Media("content://test/a", "sd", "test.flac", "Music", false)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), SunaDatabase::class.java).build()
        dao = db.library()
    }
    @After fun close() = db.close()

    @Test fun missingStorageDoesNotEraseUserState() = runBlocking {
        dao.applyScan(listOf(file), emptyList(), ScanPoint("sd", "a", 23))
        dao.save(Mark(file.uri, favorite = true))
        dao.disconnect("sd")
        assertTrue(dao.library().first().isEmpty())
        assertNull(dao.checkpoint("sd"))
        dao.applyScan(listOf(file), emptyList(), ScanPoint("sd", "b", 2))
        assertEquals(file, dao.library().first().single())
        assertTrue(dao.mark(file.uri)!!.favorite)
    }

    @Test fun playlistMovesPreserveOfflineEntriesAndNeverChangeTheActiveQueue() = runBlocking {
        dao.save(Mix("mix", "In the hills"))
        dao.add("mix", listOf("a", "offline", "b", "discard", "c"))
        dao.removeEntries("mix", listOf("discard"))
        val queue = listOf(QueueRow(0, "a"), QueueRow(1, "b"))
        dao.snapshot(queue, Playback(position = 6180), emptyList())
        val shown = setOf("a", "b", "c")
        assertTrue(dao.moveInPlaylist("mix", "a", "c", shown))
        assertEquals(listOf("b", "offline", "c", "a"), dao.members("mix").map(Entry::uri))
        assertEquals(listOf(0, 1, 2, 4), dao.members("mix").map(Entry::rank))
        assertTrue(dao.moveInPlaylist("mix", "a", "b", shown))
        assertFalse(dao.moveInPlaylist("mix", "offline", "a", shown))
        assertFalse(dao.moveInPlaylist("mix", "c", "missing", shown))
        assertEquals(listOf("a", "offline", "b", "c"), dao.members("mix").map(Entry::uri))
        assertEquals(queue, dao.queue())
        assertEquals(6180L, dao.playback()?.position)
    }

    @Test fun queueRepeatsAndPlaylistUniquenessAreIndependent() = runBlocking {
        dao.save(Mix("id", "Outside"))
        dao.add("id", listOf("a", "b", "a"))
        dao.add("id", listOf("c", "b"))
        assertEquals(listOf("a", "b", "c"), dao.members("id").map { it.uri })
        val queue = listOf(QueueRow(0, "a"), QueueRow(1, "a"))
        dao.snapshot(queue, Playback(current = 1), listOf(Resume("a", 3721)))
        dao.snapshot(null, Playback(current = 1, position = 4900), listOf(Resume("a", 4900)))
        assertEquals(queue, dao.queue())
        assertEquals(4900L, dao.position("a"))
        assertEquals(1, dao.playback()!!.current)
    }
}
