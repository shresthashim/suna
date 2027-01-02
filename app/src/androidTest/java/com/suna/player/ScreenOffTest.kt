package com.suna.player

import android.os.*
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.Lifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Short activity-stop regression in the regular suite. The extended run puts only the
 * disposable Actions emulator to sleep and observes the same session for twenty minutes.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class ScreenOffTest {
    private fun shell(command: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
    }

    @Test fun sessionKeepsPlayingWithTheActivityStopped() {
        val extended = InstrumentationRegistry.getArguments().getString("sunaScreenOff") == "true"
        if (extended) check(Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish")
        val app = ApplicationProvider.getApplicationContext<Suna>()
        val power = checkNotNull(app.getSystemService(PowerManager::class.java))
        grantMediaAccess(video = true)
        TestMedia().use { files ->
            val filename = "Suna-Screen-Off-" + System.nanoTime() + ".mp4"
            files.asset(filename, "video/mp4", "fixture.mp4")
            // Use real source and grant identities. A synthetic "lab" source is removed by
            // the service when MainActivity refreshes scoped storage on the first launch.
            val item = runBlocking {
                app.catalog.indexer.scan(app.settings.read(), force = true)
                app.catalog.snapshot().items.single { it.media.file == filename }
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val engine = runBlocking {
                    val engine = withTimeout(15_000) { app.engine.filterNotNull().first() }
                    engine.awaitRestored()
                    engine
                }
                var transitions = 0
                var lastReason = -1
                val listener = object : Player.Listener {
                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        lastReason = reason
                    }
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) transitions++
                    }
                }
                try {
                    runBlocking {
                        withContext(Dispatchers.Main) {
                            engine.player.addListener(listener)
                            engine.player.repeatMode = Player.REPEAT_MODE_ONE
                            engine.play(listOf(item), 0, listen = true, start = 0)
                        }
                        withTimeout(15_000) { engine.transport.first { it.playing && it.current?.uri == item.uri } }
                        // Give the media notification a chance to enter the foreground before leaving.
                        delay(1200)
                    }
                    if (extended) shell("input keyevent KEYCODE_SLEEP")
                    else scenario.moveToState(Lifecycle.State.CREATED)
                    runBlocking {
                        withTimeout(8_000) {
                            while (scenario.state != Lifecycle.State.CREATED || extended && power.isInteractive) delay(100)
                        }
                        val start = SystemClock.elapsedRealtime()
                        val before = Debug.getPss()
                        val cpu = android.os.Process.getElapsedCpuTime()
                        val span = if (extended) 1_200_000L else 5200L
                        val checkInterval = if (extended) 10_000L else 1000L
                        var last = -1L
                        var samples = 0
                        while (SystemClock.elapsedRealtime() - start < span) {
                            delay(checkInterval)
                            if (extended) assertFalse("Display woke up during playback", power.isInteractive)
                            assertEquals(Lifecycle.State.CREATED, scenario.state)
                            withContext(Dispatchers.Main) {
                                val player = engine.player
                                assertSame(engine, app.engine.value)
                                assertNull(player.playerError)
                                assertTrue("Stopped after $samples checks, reason $lastReason, " +
                                    "queue ${player.mediaItemCount}, state ${player.playbackState}, " +
                                    "repeat ${player.repeatMode}, position ${player.currentPosition}, " +
                                    "error ${engine.transport.value.error}", player.playWhenReady)
                                assertTrue(C.TRACK_TYPE_VIDEO in player.trackSelectionParameters.disabledTrackTypes)
                                assertFalse(engine.pipeline.waveform.visible)
                                assertFalse(engine.pipeline.meter)
                                val cursor = transitions * player.duration + player.currentPosition
                                assertTrue("Playhead stalled at $cursor after $last", cursor > last)
                                last = cursor
                                samples++
                            }
                        }
                        if (extended) {
                            val elapsed = SystemClock.elapsedRealtime() - start
                            assertTrue("Expected continuous playback, got $last ms", last >= elapsed * 95 / 100)
                            Log.i("SunaScreen", "Screen off ${elapsed}ms, checks $samples, repeats $transitions, " +
                                "cursor ${last}ms, process CPU ${android.os.Process.getElapsedCpuTime() - cpu}ms, " +
                                "process PSS ${before}KiB to ${Debug.getPss()}KiB")
                        }
                    }
                } finally {
                    if (extended) {
                        shell("input keyevent KEYCODE_WAKEUP")
                        shell("wm dismiss-keyguard")
                    }
                    runBlocking(Dispatchers.Main) {
                        engine.player.removeListener(listener)
                        engine.player.pause()
                        engine.player.repeatMode = Player.REPEAT_MODE_OFF
                        engine.player.clearMediaItems()
                    }
                }
            }
        }
        runBlocking { app.catalog.indexer.scan(app.settings.read(), change = true) }
    }
}
