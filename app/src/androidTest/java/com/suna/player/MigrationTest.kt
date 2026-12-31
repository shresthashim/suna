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

    @Test fun versionThreeKeepsMixedQueuesAndAddsAnEmptyTitleCache() {
        val name = "suna-labels.db"
        helper.createDatabase(name, 3).use { db ->
            db.execSQL("INSERT INTO QueueRow (rank,uri,shuffleRank) VALUES (0,'audius:A1',1), (1,'content://local',0)")
            db.execSQL("INSERT INTO DayTrack (day,uri,seconds) VALUES ('2026-12-31','audius:A1',180)")
        }
        helper.runMigrationsAndValidate(name, 4, true).use { db ->
            db.query("SELECT uri FROM QueueRow ORDER BY shuffleRank").use {
                assertTrue(it.moveToNext())
                assertEquals("content://local", it.getString(0))
                assertTrue(it.moveToNext())
                assertEquals("audius:A1", it.getString(0))
            }
            db.query("SELECT seconds FROM DayTrack").use {
                assertTrue(it.moveToFirst())
                assertEquals(180, it.getInt(0))
            }
            db.query("SELECT * FROM StreamTitle").use { assertFalse(it.moveToFirst()) }
        }
    }

    @Test fun versionTwoKeepsTotalsButNeverInventsDailyTracks() {
        val name = "suna-listening-days.db"
        helper.createDatabase(name, 2).use { db ->
            db.execSQL("INSERT INTO Daily (day,seconds) VALUES ('2026-12-01',1550)")
            db.execSQL("INSERT INTO QueueRow (rank,uri,shuffleRank) VALUES (0,'b',1), (1,'c',0)")
        }
        helper.runMigrationsAndValidate(name, 4, true).use { db ->
            db.query("SELECT seconds FROM Daily WHERE day = '2026-12-01'").use {
                assertTrue(it.moveToFirst())
                assertEquals(1550L, it.getLong(0))
            }
            db.query("SELECT * FROM DayTrack").use { assertFalse(it.moveToFirst()) }
            db.query("SELECT uri FROM QueueRow WHERE shuffleRank=0").use {
                assertTrue(it.moveToFirst())
                assertEquals("c", it.getString(0))
            }
        }
    }

    @Test fun versionOneKeepsQueueDuplicatesAndPlaybackPosition() {
        val name = "suna-migration.db"
        helper.createDatabase(name, 1).use { db ->
            db.execSQL("INSERT INTO QueueRow (rank,uri) VALUES (0,'a'), (1,'b'), (2,'a')")
            db.execSQL("INSERT INTO Playback (id,current,position,shuffle,repeatMode,listen) VALUES (1,2,4850,1,0,1)")
        }
        helper.runMigrationsAndValidate(name, 4, true).use { db ->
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
