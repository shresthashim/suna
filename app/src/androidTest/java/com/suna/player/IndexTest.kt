package com.suna.player

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.domain.Query
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(AndroidJUnit4::class)
class IndexTest {
    @Test fun permissionsMatchAndroidVersions() {
        val expected = when {
            Build.VERSION.SDK_INT >= 34 -> listOf(Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= 33 -> listOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
            else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        assertEquals(expected, permissions().toList())
        assertFalse(permissions().contains(Manifest.permission.INTERNET))
    }

    @Test fun genreTagIsIndexedAndSearchableAfterRefresh() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        grantMediaAccess()
        val db = Room.inMemoryDatabaseBuilder(context, SunaDatabase::class.java).build()
        val indexer = Indexer(context, db.library())
        val name = "Suna-Genre-" + System.nanoTime() + ".mp3"
        try {
            TestMedia().use { media ->
                media.asset(name, "audio/mpeg", "codecs/mpeg.mp3")
                indexer.scan(Options(), force = true)
                indexer.scan(Options(), change = true)
                assertNull(indexer.status.value.problem)
                val song = db.library().library().first().single { it.file == name }
                assertEquals("Jazz", song.genre)
                assertTrue(Query("jazz").matches(Item(song).terms))
            }
        } finally {
            db.close()
        }
    }

    @Test fun foregroundPicksUpRowsPublishedAfterABackgroundMount() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Suna>()
        grantMediaAccess()
        val db = Room.inMemoryDatabaseBuilder(app, SunaDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val catalog = Catalog(app, db, app.settings, scope)
        val name = "Suna-Remount-" + System.nanoTime() + ".mp3"
        try {
            TestMedia().use { media ->
                withContext(Dispatchers.Main) {
                    catalog.setVisible(false)
                    catalog.driveChanged()
                }
                withTimeout(10000) { catalog.indexer.status.first { it.complete } }
                media.asset(name, "audio/mpeg", "codecs/mpeg.mp3")
                assertFalse(catalog.dao.library().first().any { it.file == name })
                withContext(Dispatchers.Main) {
                    catalog.setVisible(true)
                    catalog.scan()
                }
                withTimeout(10000) { catalog.dao.library().first { rows -> rows.any { it.file == name } } }
                assertNull(catalog.indexer.status.value.problem)
            }
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }

    @Test fun indexesNewAndDeletedMedia() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        grantMediaAccess()
        val db = Room.inMemoryDatabaseBuilder(context, SunaDatabase::class.java).build()
        val indexer = Indexer(context, db.library())
        val media = TestMedia()
        val name = "Suna-Index-" + System.nanoTime() + ".wav"
        try {
            val wave = ByteBuffer.allocate(16044).order(ByteOrder.LITTLE_ENDIAN)
            wave.put("RIFF".toByteArray()).putInt(16036).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(16000)
            val uri = media.create(name, "audio/wav") { it.write(wave.array()) }
            indexer.scan(Options(), force = true)
            assertNull(indexer.status.value.problem)
            assertTrue(db.library().library().first().any { it.file == name })
            indexer.scan(Options())
            assertEquals(1, db.library().library().first().count { it.file == name })
            media.remove(uri)
            indexer.scan(Options(), change = true)
            assertFalse(db.library().library().first().any { it.file == name })
        } finally {
            db.close()
            media.close()
        }
    }
}
