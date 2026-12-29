package com.suna.player

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.Item
import com.suna.player.data.Media
import com.suna.player.data.Pref
import com.suna.player.playback.Engine
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecoveryTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private val media = TestMedia()

    private suspend fun fixture(asset: String?): Item = withContext(Dispatchers.IO) {
        val name = "Suna-Recovery-" + System.nanoTime() + ".mp4"
        val uri = media.asset(name, "video/mp4", asset ?: "fixture.mp4", damaged = asset == null)
        Item(Media(uri.toString(), "lab", name, "Movies", true, duration = 12000))
    }

    private fun testPlayer(test: suspend Engine.() -> Unit) {
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use {
                runBlocking(Dispatchers.Main) {
                    val link = SessionLink(app)
                    try {
                        val engine = withTimeout(10_000) { app.engine.filterNotNull().first() }
                        engine.awaitRestored()
                        engine.player.clearMediaItems()
                        engine.player.repeatMode = Player.REPEAT_MODE_OFF
                        engine.visible(true)
                        withTimeout(25_000) { engine.test() }
                    } finally {
                        app.engine.value?.run {
                            sleep(null)
                            player.pause()
                            player.clearMediaItems()
                            visible(false)
                        }
                        link.close()
                    }
                }
            }
        } finally {
            media.close()
        }
    }

    @Test fun damagedTrackSkipsOnceAndUserPauseCancelsRecovery() = testPlayer {
        val bad = fixture(null)
        val good = fixture("fixture.mp4")
        val queue = listOf(bad, good)
        play(queue, 0, listen = true, start = 0)
        transport.first { it.error != null && it.current == bad }
        player.pause()
        delay(850)
        assertEquals(0, player.currentMediaItemIndex)
        assertFalse(player.playWhenReady)
        play(queue, 0, listen = true, start = 0)
        transport.first { it.playing && it.current == good }
        assertNull(transport.value.error)
        assertEquals(1, player.currentMediaItemIndex)
    }

    @Test fun deletedFileAndSilentVideoDoNotAdvanceAnInaudibleQueue() = testPlayer {
        val removed = fixture("fixture.mp4")
        val silent = fixture("silent.mp4")
        withContext(Dispatchers.IO) {
            media.remove(Uri.parse(removed.uri))
        }
        play(listOf(removed), 0, listen = true, start = 0)
        transport.first { it.current == removed && it.error != null }
        assertFalse(player.playWhenReady)
        play(listOf(silent), 0, listen = true, start = 0)
        while (player.currentMediaItem?.mediaId != silent.uri || player.currentTracks.groups.isEmpty() ||
            player.playWhenReady) delay(50)
        assertFalse(player.isPlaying)
        assertNull(player.playerError)
    }

    @Test fun minimizingSilentVideoPausesUntilTheListenerReturns() = testPlayer {
        val preview = Any()
        val fullscreen = Any()
        val silent = fixture("silent.mp4")
        try {
            videoSurface(true, preview)
            play(listOf(silent), 0, listen = false, start = 0)
            while (!player.isPlaying || !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) delay(40)
            // Moving between two live surfaces must not pause a silent film.
            videoSurface(true, fullscreen)
            videoSurface(false, preview, dispose = true)
            val before = player.currentPosition
            while (player.currentPosition < before + 450) delay(40)
            assertTrue(player.playWhenReady)

            // A transient gap during a surface handoff also keeps the clock moving.
            videoSurface(false, fullscreen, dispose = true)
            delay(100)
            videoSurface(true, preview)
            delay(850)
            assertTrue(player.playWhenReady)
            assertTrue(player.currentPosition > before + 800)

            videoSurface(false, preview, dispose = true)
            delay(1_500)
            assertFalse("A video with no sound kept playing with no picture", player.playWhenReady)
            val paused = player.currentPosition
            videoSurface(true, preview)
            delay(300)
            assertFalse(player.playWhenReady)
            assertEquals(paused, player.currentPosition)
            toggle()
            while (!player.isPlaying || player.currentPosition < paused + 300) delay(40)
        } finally {
            videoSurface(false, fullscreen, dispose = true)
            videoSurface(false, preview, dispose = true)
        }
    }

    @Test fun minimizingWatchKeepsTheSoundtrackAndClockRunning() = testPlayer {
        val preview = Any()
        val clip = fixture("fixture.mp4")
        try {
            videoSurface(true, preview)
            play(listOf(clip), 0, listen = false, start = 0)
            while (!player.isPlaying || !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) delay(40)
            val before = player.currentPosition
            videoSurface(false, preview, dispose = true)
            while (player.currentPosition < before + 1_200) delay(40)
            assertTrue(player.isPlaying)
            assertTrue(player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO))
            assertFalse(player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO))
        } finally {
            videoSurface(false, preview, dispose = true)
        }
    }

    @Test fun privatePlaybackStoresNeitherActivityNorNewResumePositions() = testPlayer {
        val initial = app.settings.read()
        val clip = fixture("fixture.mp4")
        val dao = app.catalog.dao
        try {
            app.settings.set(Pref.remember, false)
            app.settings.set(Pref.history, false)
            app.settings.values.filterNotNull().first { !it[Pref.history] && !it[Pref.remember] }
            app.settings.rememberSearch("Suna-private-term")
            play(listOf(clip), 0, listen = true)
            transport.first { it.current == clip && it.playing }
            while (player.currentPosition < 1300) delay(40)
            player.pause()
            while (dao.queue().singleOrNull()?.uri != clip.uri) delay(40)
            assertEquals(initial[Pref.searches], app.settings.read()[Pref.searches])
            assertEquals(0L, dao.playback()?.position)
            assertNull(dao.position(clip.uri))
            assertNull(dao.mark(clip.uri))

            // Re-enable while stopped. Continuing from this point must count only new time.
            app.settings.set(Pref.remember, true)
            app.settings.set(Pref.history, true)
            app.settings.values.filterNotNull().first { it[Pref.history] && it[Pref.remember] }
            player.play()
            transport.first { it.playing }
            delay(1200)
            resetHistoryClock()
            player.pause()
            while ((dao.position(clip.uri) ?: 0) <= 1300) delay(40)
            assertNull(dao.mark(clip.uri))
            player.play()
            transport.first { it.playing }
            delay(1250)
            player.pause()
            while (dao.mark(clip.uri) == null) delay(40)
            assertEquals(1, dao.mark(clip.uri)?.plays)
        } finally {
            withContext(NonCancellable) {
                app.settings.set(Pref.searches, initial[Pref.searches])
                app.settings.set(Pref.history, initial[Pref.history])
                app.settings.set(Pref.remember, initial[Pref.remember])
            }
        }
    }

    @Test fun transientFocusLossRespectsResumePreferenceAndManualPause() = testPlayer {
        val manager = checkNotNull(app.getSystemService(AudioManager::class.java))
        val initial = app.settings.read()[Pref.pauseOnLoss]
        val clip = fixture("fixture.mp4")
        val interrupt = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { }
            .build()

        suspend fun focusChange(stayPaused: Boolean, pauseByHand: Boolean) {
            app.settings.set(Pref.pauseOnLoss, stayPaused)
            app.settings.values.filterNotNull().first { it[Pref.pauseOnLoss] == stayPaused }
            play(listOf(clip), 0, listen = true, start = 0)
            transport.first { it.current == clip && it.playing }
            while (player.currentPosition < 250) delay(25)
            val before = player.currentPosition
            assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(interrupt))
            try {
                transport.first { !it.playing }
                if (!stayPaused) {
                    transport.first { it.waitingForFocus }
                    assertTrue(transport.value.showPause)
                    if (pauseByHand) toggle()
                }
                if (stayPaused || pauseByHand) transport.first { !it.showPause }
                delay(300)
                assertFalse(player.isPlaying)
                assertEquals(!stayPaused && !pauseByHand, player.playWhenReady)
                assertTrue(player.currentPosition >= before)
            } finally {
                manager.abandonAudioFocusRequest(interrupt)
            }
            if (stayPaused || pauseByHand) {
                delay(500)
                assertFalse(player.playWhenReady)
                assertFalse(player.isPlaying)
                assertFalse(transport.value.waitingForFocus)
            } else {
                transport.first { it.playing }
                while (player.currentPosition <= before + 200) delay(25)
                assertEquals(clip.uri, player.currentMediaItem?.mediaId)
            }
            player.pause()
        }

        try {
            focusChange(stayPaused = false, pauseByHand = false)
            focusChange(stayPaused = false, pauseByHand = true)
            focusChange(stayPaused = true, pauseByHand = false)
        } finally {
            withContext(NonCancellable) { app.settings.set(Pref.pauseOnLoss, initial) }
        }
    }

    @Test fun rapidReplacementLoopAndEndOfTrackSleep() = testPlayer {
        val a = fixture("fixture.mp4")
        val b = fixture("fixture.mp4")
        val queue = listOf(a, b)
        repeat(40) { play(queue, it % 2, listen = true, start = 0) }
        transport.first { it.playing && it.index == 1 && it.current == b }
        enqueue(listOf(a))
        transport.first { it.queue.size == 3 }
        assertEquals(listOf(a, b, a), transport.value.queue)
        seek(1_500)
        loop()
        seek(2_500)
        loop()
        while (player.currentPosition > 2_200) delay(40)
        assertTrue(player.currentPosition >= 1_450)
        loop()
        assertNull(transport.value.loopB)
        sleep(null, end = true, fade = true)
        seek(11_100)
        while (player.playWhenReady || transport.value.endOfTrack) delay(60)
        assertFalse(player.isPlaying)
        assertEquals(1, player.currentMediaItemIndex)
        assertEquals(1f, player.volume, 0.01f)
        sleep(0)
        transport.first { it.sleepUntil == null }
    }

    @Test fun playNextAndQueueMovesFollowTheVisibleShuffleOrder() = testPlayer {
        val clip = fixture("fixture.mp4")
        val nextClip = fixture("fixture.mp4")
        val items = List(7) { n -> Item(clip.media.copy(title = "Part " + n)) }
        play(items, 0, listen = true, shuffle = true, start = 0)
        val initial = transport.first { it.playing && it.shuffle && it.queue.size == items.size }
        assertEquals(0, initial.displayedIndex)
        assertEquals(initial.order[1], player.nextMediaItemIndex)
        val first = initial.current
        val tail = initial.inPlayOrder().drop(1)

        enqueue(listOf(nextClip, nextClip), next = true)
        val inserted = transport.first { it.queue.size == 9 && it.inPlayOrder()[1] == nextClip }
        assertEquals(listOf(first, nextClip, nextClip) + tail, inserted.inPlayOrder())
        assertEquals(inserted.order[1], player.nextMediaItemIndex)
        next()
        val second = transport.first { it.playing && it.current == nextClip }
        assertEquals(1, second.displayedIndex)
        move(8, 2)
        val moved = transport.first { it.inPlayOrder()[2] == tail.last() }
        assertEquals(second.index, moved.index)
        assertEquals(moved.order[2], player.nextMediaItemIndex)
        player.removeMediaItem(moved.order[0])
        val remaining = transport.first { it.queue.size == 8 }
        assertEquals(moved.inPlayOrder().drop(1), remaining.inPlayOrder())
        assertEquals(0, remaining.displayedIndex)
        player.pause()
        val dao = app.catalog.dao
        withTimeout(5_000) {
            while (dao.queue().sortedBy { it.shuffleRank }.map { it.rank } != remaining.order) delay(50)
        }
        assertTrue(dao.playback()?.shuffle == true)
        shuffle()
        val regular = transport.first { !it.shuffle }
        assertEquals(remaining.current, regular.current)
        assertEquals(regular.queue, regular.inPlayOrder())
        assertEquals(regular.index, regular.displayedIndex)
    }

    @Test fun largeQueueRetainsTheCurrentRecordingAfterReorder() = testPlayer {
        val file = fixture("fixture.mp4")
        // Deliberate repeated URIs make this a queue and session stress test on a single decoder.
        val records = List(2_000) { i -> Item(file.media.copy(title = "Part $i")) }
        val start = android.os.SystemClock.elapsedRealtime()
        play(records, 1_500, listen = true, start = 0)
        transport.first { it.playing && it.index == 1_500 && it.queue.size == 2_000 }
        val elapsed = android.os.SystemClock.elapsedRealtime() - start
        player.moveMediaItem(1_500, 0)
        transport.first { it.index == 0 && it.current == records[1_500] }
        player.removeMediaItems(1, 1_000)
        transport.first { it.queue.size == 1_001 }
        player.pause()
        assertEquals(records[1_500], transport.value.current)
        withTimeout(8_000) {
            while (app.catalog.dao.queue().size != 1_001) delay(100)
        }
        assertEquals(0, app.catalog.dao.playback()?.current)
        android.util.Log.i("SunaQueue", "First playback for 2,000 entries took $elapsed ms")
    }
}
