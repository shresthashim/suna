package com.suna.player

import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var catalog: Catalog
    private val dao get() = catalog.dao
    private val source = if (Build.VERSION.SDK_INT >= 29) "store:external_primary:false" else "store:external:false"
    private val song = Media("content://media/audio/5", source, "A.flac", "Music", false, duration = 123000, size = 888)
    private val other = song.copy(uri = "content://media/audio/8", file = "B.flac")
    private val mark = Mark(song.uri, true, title = "साँझ", plays = 12, lastPlayed = 2200)
    private val day = "2026-01-15"

    @Before fun open() {
        grantMediaAccess()
        val db = Room.inMemoryDatabaseBuilder(app, SunaDatabase::class.java).build()
        catalog = Catalog(app, db, app.settings, scope)
    }
    @After fun close() = runBlocking {
        // Room can still be reading stream IDs after cancellation has been requested.
        scope.coroutineContext.job.cancelAndJoin()
        if (::catalog.isInitialized) catalog.db.close()
    }

    @Test fun portableBackupKeepsOrderLyricsAndPositionsWithoutExposingUnmountedFiles() = runBlocking {
        val unavailable = other.copy(uri = "content://private/secret", file = "secret.flac", source = "store:gone:false")
        dao.store(listOf(song, other, unavailable))
        dao.save(mark)
        dao.save(Sidecar(song.uri, "[00:04.01]हिमाल"))
        dao.save(Bookmark(song.uri, 5500, "0:05"))
        dao.save(Resume(song.uri, 9555))
        dao.save(Daily(day, 250))
        val old = catalog.create("Mix", listOf(other.uri, unavailable.uri, song.uri))
        val text = catalog.backup().decodeToString()
        assertFalse("secret" in text)
        assertEquals(2, JSONObject(text).getJSONArray("media").length())
        catalog.delete(old)
        dao.missing(listOf(song.uri))
        val moved = song.copy(uri = "content://media/audio/21")
        dao.store(listOf(moved))
        dao.save(Daily(day, 450))
        assertEquals(RestoreResult(2, 0, 1), catalog.restore(text))
        assertEquals(mark.copy(uri = moved.uri), dao.mark(moved.uri))
        assertEquals("[00:04.01]हिमाल", dao.lyrics(moved.uri)?.lyrics)
        assertTrue(dao.bookmarks().first().any { it.uri == moved.uri && it.position == 5500L })
        assertEquals(9555L, dao.position(moved.uri))
        assertEquals(450L, dao.seconds(day))
        val id = dao.mixes().first().single().id
        assertEquals(listOf(other.uri, moved.uri), dao.members(id).map(Entry::uri))
        dao.save(Daily(day, 10))
        catalog.restore(text)
        assertEquals(250L, dao.seconds(day))
    }

    @Test fun earlierSchemaSkipsMissingAndAmbiguousMatches() = runBlocking {
        dao.store(listOf(song, other, other.copy(uri = "content://other/B")))
        val text = """{"playlists":[{"name":"Old","items":["content://old/a","content://old/b","content://old/c"]}],
            "media":[
                {"uri":"content://old/a","folder":"Music","file":"A.flac","bytes":888,"bookmarks":[1611]},
                {"uri":"content://old/b","folder":"Music","file":"B.flac","bytes":888,"bookmarks":[]},
                {"uri":"content://old/c","folder":"Music","file":"C.flac","bytes":888,"bookmarks":[]}
            ],"suna":1}"""
        assertEquals(RestoreResult(1, 2, 1), catalog.restore(text))
        assertEquals(song.uri, dao.entries().first().single().uri)
        assertEquals(1611L, dao.bookmarks().first().single().position)
        assertNull(dao.file("content://old/c"))
    }

    @Test fun twoOldFilesWithTheSamePathNeverOverwriteOneLocalRecording() = runBlocking {
        dao.store(listOf(song))
        dao.save(mark)
        dao.save(Resume(song.uri, 7500))
        val paths = """{"suna":1,"playlists":[{"name":"Trip","items":["content://old/a","content://old/b"]}],
            "media":[
                {"uri":"content://old/a","folder":"Music","file":"A.flac","bytes":888,"bookmarks":[1800],"position":2100},
                {"uri":"content://old/b","folder":"Music","file":"A.flac","bytes":888,"bookmarks":[2000],"position":3400}
            ]}"""
        assertEquals(RestoreResult(0, 2, 1), catalog.restore(paths))
        assertEquals(7500L, dao.position(song.uri))
        assertEquals(mark, dao.mark(song.uri))
        assertTrue(dao.bookmarks().first().isEmpty())
        assertTrue(dao.entries().first().isEmpty())

        val exact = paths.replace("content://old/a", song.uri)
        assertEquals(RestoreResult(1, 1, 1), catalog.restore(exact))
        assertEquals(2100L, dao.position(song.uri))
        assertEquals(1800L, dao.bookmarks().first().single().position)
        assertEquals(song.uri, dao.entries().first().single().uri)
    }

    @Test fun databaseFailureAtTheLastRowRollsBackTheEntireValidatedBackup() = runBlocking {
        dao.store(listOf(song))
        dao.save(mark)
        dao.save(Daily(day, 470))
        val mix = catalog.create("Morning", listOf(song.uri))
        val backup = catalog.backup().decodeToString()
        catalog.delete(mix)
        val original = mark.copy(title = "Original")
        dao.save(original)
        dao.clearDays()
        catalog.db.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER interrupt_restore BEFORE INSERT ON Daily
            BEGIN SELECT RAISE(ABORT, 'interrupted restore'); END
        """.trimIndent())
        val failure = runCatching { catalog.restore(backup) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty(), failure?.message?.contains("interrupted restore") == true)
        assertEquals(original, dao.mark(song.uri))
        assertTrue(dao.mixes().first().isEmpty())
        assertTrue(dao.entries().first().isEmpty())
        assertNull(dao.seconds(day))
    }

    @Test fun malformedTailLeavesEveryRecordUntouched() = runBlocking {
        dao.store(listOf(song))
        dao.save(mark)
        dao.save(Daily(day, 680))
        val good = catalog.backup().decodeToString()
        val original = mark.copy(favorite = false, title = "Untouched")
        dao.save(original)
        dao.save(Daily(day, 5))
        for (bad in listOf(good.dropLast(2), good + "[]", good.dropLast(1) + ""","suna":1}""",
            good.replace("\"suna\":1", "\"suna\":2"), good.replace("\"days\":[", "\"days\":[" + "[".repeat(10000)))) {
            assertTrue(runCatching { catalog.restore(bad) }.isFailure)
            assertEquals(original, dao.mark(song.uri))
            assertEquals(5L, dao.seconds(day))
            assertTrue(dao.mixes().first().isEmpty())
        }
    }
}
