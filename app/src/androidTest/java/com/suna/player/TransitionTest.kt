package com.suna.player

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
class TransitionTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private val resolver = app.contentResolver

    @RequiresApi(29)
    private fun tone(hz: Int, rate: Int, clean: MutableList<Uri>): Item {
        val file = "Transition-" + hz + "-" + System.nanoTime() + ".wav"
        val uri = checkNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file)
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        clean += uri
        val frames = 5 * rate
        val bytes = frames * 4
        val wave = ByteBuffer.allocate(bytes + 44).order(ByteOrder.LITTLE_ENDIAN)
        wave.put("RIFF".toByteArray()).putInt(bytes + 36).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(rate).putInt(rate * 4).putShort(4).putShort(16)
            .put("data".toByteArray()).putInt(bytes)
        repeat(frames) { i ->
            val sample = (1000.0 * sin(2 * PI * i * hz / rate)).toInt().toShort()
            wave.putShort(sample).putShort(sample)
        }
        resolver.openOutputStream(uri)!!.use { it.write(wave.array()) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return Item(Media(uri.toString(), "test", file, "Music", false, duration = 5_000))
    }

    @Test fun overlapUsesOnePlayerAndFallsBackForDifferentRates() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        verifyTransition(false)
    }

    @Test fun compressedAudioUsesTheSameTransitionPath() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        verifyTransition(true)
    }

    @RequiresApi(29)
    private fun mp3(clean: MutableList<Uri>): Item {
        val name = "Transition-" + System.nanoTime() + ".mp3"
        val uri = checkNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        clean += uri
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        resolver.openOutputStream(uri)!!.use { dest -> assets.open("transition.mp3").use { it.copyTo(dest) } }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return Item(Media(uri.toString(), "test", name, "Music", false, duration = 5_000))
    }

    @RequiresApi(29)
    private fun verifyTransition(compressed: Boolean) {
        val clean = mutableListOf<Uri>()
        try {
            val pair = if (compressed) listOf(mp3(clean), mp3(clean))
                else listOf(tone(180, 44100, clean), tone(240, 44100, clean))
            val items = pair + tone(300, 48000, clean)
            ActivityScenario.launch(ComponentActivity::class.java).use {
                runBlocking {
                    val previous = app.settings.read()[Pref.crossfade]
                    app.settings.set(Pref.crossfade, 1)
                    val link = withContext(Dispatchers.Main) { SessionLink(app) }
                    val engine = withTimeout(10_000) { app.engine.filterNotNull().first() }
                    try {
                        engine.awaitRestored()
                        val before = engine.pipeline.crossfade.mixedFrames
                        withContext(Dispatchers.Main) {
                            engine.player.repeatMode = Player.REPEAT_MODE_OFF
                            engine.play(items, 0, start = 0)
                        }
                        withTimeout(8000) { engine.transport.first { state -> state.playing && state.current == items.first() } }
                        val start = SystemClock.elapsedRealtime()
                        withTimeout(15_000) { engine.transport.first { state -> state.index == 2 && state.playing } }
                        val elapsed = SystemClock.elapsedRealtime() - start
                        val mixed = engine.pipeline.crossfade.mixedFrames - before
                        android.util.Log.i("TransitionTest", "Mixed $mixed frames. Third item reached in $elapsed ms")
                        // MP3 encoder delay and padding can shift the cut by a few codec frames.
                        val range = if (compressed) 41000L..46000L else 44090L..44110L
                        assertTrue("Expected a one-second overlap, mixed $mixed frames", mixed in range)
                        assertTrue("Unexpected transition time of $elapsed ms", elapsed in 8_400..10_500)
                        withContext(Dispatchers.Main) { assertSame(engine, app.engine.value) }
                    } finally {
                        withContext(Dispatchers.Main) {
                            engine.player.pause()
                            engine.player.clearMediaItems()
                            link.close()
                        }
                        app.settings.set(Pref.crossfade, previous)
                    }
                }
            }
        } finally {
            clean.forEach { resolver.delete(it, null, null) }
        }
    }
}
