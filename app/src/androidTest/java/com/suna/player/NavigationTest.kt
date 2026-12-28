package com.suna.player

import android.Manifest
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.analytics.AnalyticsListener
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()

    private fun waitFor(matcher: SemanticsMatcher) {
        try {
            screen.waitUntil(8_000) { screen.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (failure: ComposeTimeoutException) {
            screen.onRoot().printToLog("SunaScreen")
            throw failure
        }
    }

    // AndroidView and SurfaceView pixels aren't part of a Compose semantics screenshot.
    // Sample the red mountains of our fixture away from transport icons and subtitles.
    private fun expectVideoFrame() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val start = android.os.SystemClock.elapsedRealtime()
        screen.waitUntil(4_000) {
            if (android.os.SystemClock.elapsedRealtime() - start < 420) return@waitUntil false
            val frame = screen.onAllNodesWithTag("video-frame", useUnmergedTree = true)
                .fetchSemanticsNodes().singleOrNull()?.boundsInWindow ?: return@waitUntil false
            if (frame.width < 1 || frame.height < 1) return@waitUntil false
            val raw = automation.takeScreenshot() ?: return@waitUntil false
            val pixels = if (raw.config == Bitmap.Config.HARDWARE)
                raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() } else raw
            try {
                (14..86 step 4).count { fraction ->
                    val x = (frame.left + frame.width * fraction / 100).toInt().coerceIn(0, pixels.width - 1)
                    val y = frame.center.y.toInt().coerceIn(0, pixels.height - 1)
                    val c = pixels.getPixel(x, y)
                    Color.red(c) > Color.green(c) + 18 && Color.red(c) > Color.blue(c) + 10
                } >= 5
            } finally {
                pixels.recycle()
            }
        }
    }

    @Test fun onboardingSearchPlaybackAndPlaylist() {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        val app = screen.activity.application as Suna
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resolver = app.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "Suna-Navigation-" + System.nanoTime() + ".mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }))
        try {
            resolver.openOutputStream(uri)!!.use { dest -> instrumentation.context.assets.open("fixture.mp4").use { it.copyTo(dest) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            runBlocking { app.settings.set(Pref.welcomed, false) }
            waitFor(hasText("Skip for now"))
            screen.onNodeWithText("Choose a folder").assertHasClickAction().assertIsDisplayed()
            screen.onNodeWithText("Skip for now").performClick()
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName,
                if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE)
            app.catalog.scan(true)
            waitFor(hasContentDescription("Settings"))
            screen.onNodeWithText("Search").performClick()
            waitFor(hasSetTextAction())
            val name = runBlocking { app.catalog.dao.library().firstWithNavigationTitle() }
            assertTrue(name.isNotBlank())
            screen.onNode(hasSetTextAction()).performTextInput("Suna Navigation")
            waitFor(hasText(name))
            screen.onNodeWithText(name).performClick()
            waitFor(hasContentDescription("Fullscreen"))
            expectVideoFrame()
            screen.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            screen.waitUntil(3_000) { !screen.activityRule.scenario.state.isAtLeast(Lifecycle.State.STARTED) }
            screen.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            waitFor(hasContentDescription("Fullscreen"))
            expectVideoFrame()
            screen.onNodeWithContentDescription("Fullscreen").performClick()
            waitFor(hasContentDescription("Listen only"))
            expectVideoFrame()
            screen.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitFor(hasContentDescription("Fullscreen"))
            expectVideoFrame()
            screen.onNodeWithContentDescription("Fullscreen").performClick()
            waitFor(hasContentDescription("Listen only"))
            expectVideoFrame()
            screen.onNodeWithContentDescription("Listen only").performClick()
            waitFor(hasContentDescription("Minimize player"))
            checkReturnToWatch(app)
            screen.onNodeWithContentDescription("Equalizer").performClick()
            waitFor(hasText("Audio processing"))
            screen.onNode(hasText(name) and hasClickAction()).performClick()
            waitFor(hasContentDescription("Minimize player"))
            // The mini player should return to the original player, without another
            // equalizer page sitting between the player and search.
            screen.onNodeWithContentDescription("Minimize player").performClick()
            waitFor(hasText("Playlists") and hasClickAction())
            screen.onAllNodes(hasText("Playlists") and hasClickAction()).onLast().performClick()
            waitFor(hasContentDescription("Create playlist"))
            screen.onNodeWithContentDescription("Create playlist").performClick()
            waitFor(hasSetTextAction())
            screen.onNode(hasSetTextAction()).performTextInput("Mountain mix")
            screen.onNodeWithText("Create").performClick()
            waitFor(hasText("Mountain mix"))
            screen.waitUntil(5000) {
                runBlocking { app.catalog.dao.mixes().first().any { it.name == "Mountain mix" } }
            }
            val mix = runBlocking { app.catalog.dao.mixes().first().first { it.name == "Mountain mix" } }
            waitFor(hasContentDescription("Add to this playlist"))
            screen.onNodeWithContentDescription("Add to this playlist").performClick()
            waitFor(hasSetTextAction())
            screen.onNode(hasSetTextAction()).performTextInput("Suna Navigation")
            val candidate = hasText(name) and hasClickAction() and hasAnyAncestor(hasScrollAction())
            waitFor(candidate)
            screen.onNode(candidate).performClick().assertIsSelected()
            screen.onNodeWithText("Songs").performClick()
            waitFor(hasText("No matches"))
            screen.activityRule.scenario.recreate()
            waitFor(hasText("Add 1"))
            screen.onNodeWithText("Add 1").performClick()
            waitFor(hasContentDescription("Playlist options"))
            screen.waitUntil(5000) {
                runBlocking { app.catalog.dao.members(mix.id).singleOrNull()?.uri?.substringAfterLast('/') == uri.lastPathSegment }
            }
            screen.onNodeWithContentDescription("Back").assertHasClickAction()
            screen.onNodeWithContentDescription("Add to this playlist").performClick()
            waitFor(hasSetTextAction())
            screen.onNode(hasSetTextAction()).performTextInput("Suna Navigation")
            waitFor(hasText("No matches"))
            screen.onNodeWithText("Add").assertIsNotEnabled()
            screen.onNodeWithContentDescription("Back").performClick()
            waitFor(hasText("Mountain mix"))
        } finally {
            screen.runOnUiThread { app.engine.value?.player?.pause() }
            resolver.delete(uri, null, null)
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun checkReturnToWatch(app: Suna) {
        val engine = checkNotNull(app.engine.value)
        val player = engine.player
        screen.runOnUiThread {
            player.seekTo(3900)
            player.play()
        }
        screen.waitUntil(5000) {
            screen.runOnUiThread {
                player.isPlaying && player.currentPosition > 4430 &&
                    !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)
            }
        }
        val underruns = AtomicInteger()
        val audio = object : AnalyticsListener {
            override fun onAudioUnderrun(eventTime: AnalyticsListener.EventTime, bufferSize: Int,
                bufferSizeMs: Long, elapsedSinceLastFeedMs: Long) {
                underruns.incrementAndGet()
            }
        }
        val rebuffer = AtomicInteger()
        val firstFrame = AtomicLong()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_BUFFERING) rebuffer.incrementAndGet()
            }
            override fun onRenderedFirstFrame() {
                firstFrame.compareAndSet(0, SystemClock.elapsedRealtime())
            }
        }
        val before = screen.runOnUiThread {
            player.addListener(listener)
            player.addAnalyticsListener(audio)
            player.currentPosition to SystemClock.elapsedRealtime()
        }
        try {
            screen.onNodeWithText("Watch").performClick()
            screen.waitUntil(6000) { firstFrame.get() > 0L }
            expectVideoFrame()
            val after = screen.runOnUiThread { player.currentPosition to SystemClock.elapsedRealtime() }
            val travel = after.first - before.first
            val elapsed = after.second - before.second
            val ms = firstFrame.get() - before.second
            android.util.Log.i("SunaWatch", "firstFrame=$ms ms, clock=$travel ms, elapsed=$elapsed ms, " +
                "rebuffer=" + rebuffer.get() + ", underruns=" + underruns.get())
            assertTrue(travel > 0)
            assertEquals(0, rebuffer.get())
            assertEquals(0, underruns.get())
        } finally {
            screen.runOnUiThread {
                player.removeListener(listener)
                player.removeAnalyticsListener(audio)
            }
        }
    }

    private suspend fun kotlinx.coroutines.flow.Flow<List<Media>>.firstWithNavigationTitle() =
        kotlinx.coroutines.withTimeout(10_000) {
            first { list -> list.any { it.file.startsWith("Suna-Navigation-") } }
                .first { it.file.startsWith("Suna-Navigation-") }.title
        }
}
