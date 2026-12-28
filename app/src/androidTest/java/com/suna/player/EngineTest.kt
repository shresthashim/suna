package com.suna.player

import android.content.ContentValues
import android.media.AudioManager
import android.media.Spatializer
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.lifecycle.Lifecycle
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import com.suna.player.playback.*
import com.suna.player.launcher.WidgetCommand
import com.suna.player.launcher.widgetIntent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class EngineTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()
    private suspend fun until(condition: () -> Boolean) {
        withTimeout(15_000) {
            while (!withContext(Dispatchers.Main) { condition() }) delay(100)
        }
    }

    @Test fun switchesTracksAndKeepsAudioInBackground() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val resolver = app.contentResolver
        val clips = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val name = "Suna-Playback-" + System.nanoTime() + ".mp4"
        val uri = checkNotNull(resolver.insert(clips, ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }))
        try {
            val assets = InstrumentationRegistry.getInstrumentation().context.assets
            resolver.openOutputStream(uri)!!.use { dest -> assets.open("fixture.mp4").use { it.copyTo(dest) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            val item = Item(Media(uri.toString(), "test", name, "Movies", true))
            ActivityScenario.launch(ComponentActivity::class.java).use { activity ->
                runBlocking {
                    val link = withContext(Dispatchers.Main) { SessionLink(app) }
                    val owner = Any()
                    val visualize = app.settings.read()[Pref.visualizer]
                    try {
                        app.settings.set(Pref.visualizer, true)
                        val engine = withTimeout(10000) { app.engine.filterNotNull().first() }
                        val player = engine.player
                        val spatial = withTimeout(5000) { engine.spatial.status.filterNotNull().first() }
                        assertTrue(spatial.detail.isNotBlank())
                        if (Build.VERSION.SDK_INT >= 32) {
                            val system = app.getSystemService(AudioManager::class.java).spatializer
                            if (system.immersiveAudioLevel == Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE) {
                                assertFalse(spatial.supported)
                            }
                        }
                        until { link.future.isDone }
                        val controller = link.future.get()
                        withContext(Dispatchers.Main) {
                            engine.visible(true)
                            engine.videoSurface(true, owner)
                            engine.play(listOf(item, item), 0, listen = true, start = 0)
                        }
                        until { player.isPlaying && player.currentPosition > 350 }
                        until { engine.transport.value.route.fromTrack }
                        assertTrue(engine.transport.value.route.label.isNotBlank())
                        withContext(Dispatchers.Main) {
                            assertFalse(engine.pipeline.meter)
                            engine.meterVisible(owner, true)
                        }
                        until { engine.pipeline.meter }
                        withContext(Dispatchers.Main) {
                            assertFalse(player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO))
                            assertTrue(player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO))
                            engine.listen(false)
                        }
                        until { player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO) && player.isPlaying }
                        val before = withContext(Dispatchers.Main) {
                            assertTrue(player.currentPosition >= 300)
                            engine.listen(true)
                            engine.videoSurface(false, owner)
                            engine.visible(false)
                            assertFalse(engine.pipeline.meter)
                            engine.meterVisible(owner, false)
                            player.currentPosition
                        }
                        activity.moveToState(Lifecycle.State.CREATED)
                        until { !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO) && player.currentPosition >= before + 900 }
                        withContext(Dispatchers.Main) { controller.pause() }
                        until { !player.isPlaying }
                        app.widgetIntent(WidgetCommand.TOGGLE).send()
                        until { player.isPlaying }
                        app.widgetIntent(WidgetCommand.TOGGLE).send()
                        until { !player.isPlaying }
                        activity.moveToState(Lifecycle.State.RESUMED)
                        withContext(Dispatchers.Main) {
                            controller.play()
                            engine.seek(11200)
                        }
                        until { player.currentMediaItemIndex == 1 && player.isPlaying }
                        withContext(Dispatchers.Main) { engine.sleep(0) }
                        until { !player.isPlaying }
                        withContext(Dispatchers.Main) { player.clearMediaItems() }
                    } finally {
                        withContext(Dispatchers.Main) {
                            app.engine.value?.run {
                                player.pause()
                                meterVisible(owner, false)
                                videoSurface(false, owner, dispose = true)
                                visible(false)
                            }
                            link.close()
                        }
                        app.settings.set(Pref.visualizer, visualize)
                    }
                }
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }
}
