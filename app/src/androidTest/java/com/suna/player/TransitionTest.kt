package com.suna.player

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
class TransitionTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private val media = TestMedia()

    private fun tone(hz: Int, rate: Int): Item {
        val file = "Transition-" + hz + "-" + System.nanoTime() + ".wav"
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
        val uri = media.create(file, "audio/wav") { it.write(wave.array()) }
        return Item(Media(uri.toString(), "test", file, "Music", false, duration = 5_000))
    }

    @Test fun overlapUsesOnePlayerAndFallsBackForDifferentRates() {
        verifyTransition(false)
    }

    @Test fun compressedAudioUsesTheSameTransitionPath() {
        verifyTransition(true)
    }

    private fun mp3(): Item {
        val name = "Transition-" + System.nanoTime() + ".mp3"
        val uri = media.asset(name, "audio/mpeg", "transition.mp3")
        return Item(Media(uri.toString(), "test", name, "Music", false, duration = 5_000))
    }

    private fun verifyTransition(compressed: Boolean) {
        media.use {
            val pair = if (compressed) listOf(mp3(), mp3())
                else listOf(tone(180, 44100), tone(240, 44100))
            val items = pair + tone(300, 48000)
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
        }
    }
}
