package com.suna.player

import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.Item
import com.suna.player.data.Media
import com.suna.player.playback.Engine
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class RecoveryTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private val inserted = mutableListOf<Uri>()

    private suspend fun fixture(asset: String?): Item = withContext(Dispatchers.IO) {
        val name = "Suna-Recovery-" + System.nanoTime() + ".mp4"
        val resolver = app.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        inserted += uri
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        checkNotNull(resolver.openOutputStream(uri)).use { out ->
            if (asset == null) out.write(ByteArray(8192) { 42 })
            else assets.open(asset).use { it.copyTo(out) }
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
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
            inserted.forEach { app.contentResolver.delete(it, null, null) }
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
            val uri = inserted.removeAt(0)
            assertEquals(1, app.contentResolver.delete(uri, null, null))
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
}
