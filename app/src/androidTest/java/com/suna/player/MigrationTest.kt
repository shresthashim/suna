package com.suna.player

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.SunaDatabase
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SunaDatabase::class.java)

    @Test fun versionOneKeepsQueueDuplicatesAndPlaybackPosition() {
        val name = "suna-migration.db"
        helper.createDatabase(name, 1).use { db ->
            db.execSQL("INSERT INTO QueueRow (rank,uri) VALUES (0,'a'), (1,'b'), (2,'a')")
            db.execSQL("INSERT INTO Playback (id,current,position,shuffle,repeatMode,listen) VALUES (1,2,4850,1,0,1)")
        }
        helper.runMigrationsAndValidate(name, 2, true).use { db ->
            db.query("SELECT uri,shuffleRank FROM QueueRow ORDER BY rank").use { cursor ->
                for (uri in listOf("a", "b", "a")) {
                    assertTrue(cursor.moveToNext())
                    assertEquals(uri, cursor.getString(0))
                    assertTrue(cursor.isNull(1))
                }
                assertFalse(cursor.moveToNext())
            }
            db.query("SELECT current,position,shuffle,listen FROM Playback").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(listOf(2, 4850, 1, 1), (0..3).map(cursor::getInt))
            }
        }
    }
}
