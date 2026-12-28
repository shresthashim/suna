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
