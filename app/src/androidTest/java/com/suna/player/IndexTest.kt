package com.suna.player

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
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

    @Test fun indexesNewAndDeletedMedia() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT >= 30)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.grantRuntimePermission(context.packageName,
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE)
        val db = Room.inMemoryDatabaseBuilder(context, SunaDatabase::class.java).build()
        val indexer = Indexer(context, db.library())
        val resolver = context.contentResolver
        val name = "Suna-Index-" + System.nanoTime() + ".wav"
        val uri = checkNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }))
        var removed = false
        try {
            val wave = ByteBuffer.allocate(16044).order(ByteOrder.LITTLE_ENDIAN)
            wave.put("RIFF".toByteArray()).putInt(16036).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(16000)
            resolver.openOutputStream(uri)!!.use { it.write(wave.array()) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            indexer.scan(Options(), force = true)
            assertNull(indexer.status.value.problem)
            assertTrue(db.library().library().first().any { it.file == name })
            indexer.scan(Options())
            assertEquals(1, db.library().library().first().count { it.file == name })
            assertEquals(1, resolver.delete(uri, null, null))
            removed = true
            indexer.scan(Options(), change = true)
            assertFalse(db.library().library().first().any { it.file == name })
        } finally {
            if (!removed) resolver.delete(uri, null, null)
            db.close()
        }
    }
}
