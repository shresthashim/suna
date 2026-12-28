package com.suna.measure

import android.Manifest
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal const val TARGET = "com.suna.player.benchmark"
internal const val PREFIX = "Suna Timing "

/** Give each run its own real local files. Never clean up using a name or folder wildcard. */
class LibraryFixture : ExternalResource() {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val resolver get() = instrumentation.context.contentResolver
    private val owned = mutableListOf<Uri>()

    override fun before() {
        instrumentation.uiAutomation.grantRuntimePermission(TARGET,
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE)
        val wav = silence()
        val run = System.nanoTime().toString().takeLast(7)
        try {
            repeat(48) { n ->
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, PREFIX + run + " " + n + ".wav")
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val uri = checkNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values))
                owned += uri
                checkNotNull(resolver.openOutputStream(uri)).use { it.write(wav) }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                check(resolver.update(uri, values, null, null) == 1)
            }
        } catch (failure: Throwable) {
            after()
            throw failure
        }
    }

    override fun after() {
        owned.forEach { resolver.delete(it, null, null) }
        owned.clear()
    }

    private fun silence(): ByteArray {
        val size = 8_000 * 2 * 12
        return ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(36 + size).put("WAVEfmt ".toByteArray())
            putInt(16).putShort(1).putShort(1).putInt(8_000).putInt(16_000)
            putShort(2).putShort(16).put("data".toByteArray()).putInt(size)
        }.array()
    }
}
