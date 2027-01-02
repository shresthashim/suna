package com.suna.player

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.os.PatternMatcher
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.compose.state.PresentationState
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.suna.player.ui.Model
import com.suna.player.ui.Page
import com.suna.player.ui.observeOnMain
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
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
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun expectVideoFrame() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val start = android.os.SystemClock.elapsedRealtime()
        var frames = 0
        var screenshots = 0
        var best = 0
        val hasPicture: () -> Boolean = check@{
            if (android.os.SystemClock.elapsedRealtime() - start < 420) return@check false
            val frame = screen.onAllNodesWithTag("video-frame", useUnmergedTree = true)
                .fetchSemanticsNodes().singleOrNull()?.boundsInWindow ?: return@check false
            if (frame.width < 1 || frame.height < 1) return@check false
            frames++
            val raw = automation.takeScreenshot() ?: return@check false
            screenshots++
            val pixels = if (raw.config == Bitmap.Config.HARDWARE)
                raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() } else raw
            try {
                (14..86 step 4).count { fraction ->
                    val x = (frame.left + frame.width * fraction / 100).toInt().coerceIn(0, pixels.width - 1)
                    val y = frame.center.y.toInt().coerceIn(0, pixels.height - 1)
                    val c = pixels.getPixel(x, y)
                    Color.red(c) > Color.green(c) + 18 && Color.red(c) > Color.blue(c) + 10
                }.also { best = maxOf(best, it) } >= 5
            } finally {
                pixels.recycle()
            }
        }
        try {
            screen.waitUntil(8_000, hasPicture)
        } catch (timeout: ComposeTimeoutException) {
            val playback = screen.runOnUiThread {
                val player = (screen.activity.application as Suna).engine.value?.player
                if (player == null) "disconnected" else with(player) {
                    "state=$playbackState position=$currentPosition/$duration " +
                        "surface=$surfaceSize video=${currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)}"
                }
            }
            throw AssertionError("Expected visible video. Frames $frames, captures $screenshots, " +
                "best $best/19, $playback", timeout)
        }
    }

    @Test fun preGrantedAccessOpensTheLibraryFromWelcome() {
        val app = screen.activity.application as Suna
        grantMediaAccess()
        grantMediaAccess(video = true)
        runBlocking { app.settings.set(Pref.welcomed, false) }
        screen.activityRule.scenario.recreate()
        waitFor(hasText("Open library"))
        // Revoking live permissions would kill the instrumentation process.
        // Exercise each limited welcome state, then open with the actual grants.
        for (access in listOf(Access(true, false, false), Access(false, true, false),
            Access(false, false, true), Access(true, false, true))) {
            screen.activityRule.scenario.onActivity { ViewModelProvider(it)[Model::class.java].access = access }
            screen.onNodeWithText("Open library").assertIsDisplayed().assertHasClickAction()
            screen.onNodeWithText("Allow media access").assertDoesNotExist()
            screen.onNodeWithText("Choose a folder").assertIsDisplayed()
        }
        screen.activityRule.scenario.onActivity { ViewModelProvider(it)[Model::class.java].refreshAccess() }
        screen.onNodeWithText("Open library").performClick()
        waitFor(hasContentDescription("Refresh"))
        screen.onNodeWithContentDescription("Refresh").assertIsDisplayed()
        assertTrue(runBlocking { app.settings.read()[Pref.welcomed] })
    }

    @Test fun optInShowsAnOnlineTabAndTheManagerIsAccessibleWithoutUsingAProvider() {
        val app = screen.activity.application as Suna
        val options = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        try {
            runBlocking {
                app.settings.set(Pref.welcomed, true)
                app.settings.set(Pref.labels, true)
                app.settings.set(Pref.online, false)
            }
            waitFor(hasText("Search"))
            screen.onNodeWithText("Search").performClick()
            screen.onNodeWithText("Online").performClick()
            screen.onNodeWithText("Enable online music").performScrollTo().performClick()
            waitFor(hasContentDescription("Download manager"))
            screen.onNodeWithText("Online").assertIsDisplayed().assertIsSelected()
            screen.onNodeWithText("Made for You").assertIsDisplayed()
            screen.onNodeWithText("Home").performClick()
            screen.onNodeWithText("Online").assertIsDisplayed().performClick()
            screen.onNodeWithText("Online").assertIsSelected()
            screen.onRoot().captureFixture("online-nav")
            screen.onNodeWithContentDescription("Download manager").performClick()
            waitFor(hasText("Download on Wi-Fi only"))
            screen.onNodeWithText("Download on Wi-Fi only").performClick()
            screen.waitUntil(5_000) { model.options[Pref.wifiDownloads] != options[Pref.wifiDownloads] }
            screen.onNodeWithContentDescription("Back").performClick()
            waitFor(hasContentDescription("Privacy settings"))
            screen.onNodeWithContentDescription("Privacy settings").performClick()
            screen.onNodeWithText("Online music").performScrollTo().assertIsOn().performClick()
            screen.waitUntil(5_000) { !model.options[Pref.online] }
            screen.runOnIdle { model.home(Page.Home) }
            screen.onNodeWithText("Online").assertDoesNotExist()
        } finally {
            runBlocking {
                app.settings.set(Pref.online, options[Pref.online])
                app.settings.set(Pref.wifiDownloads, options[Pref.wifiDownloads])
                app.settings.set(Pref.labels, options[Pref.labels])
                app.settings.set(Pref.welcomed, options[Pref.welcomed])
            }
        }
    }

    @Test fun aboutOffersBothCatalogsAndOpensTheReleaseOnlyOnTap() {
        val app = screen.activity.application as Suna
        val options = runBlocking { app.settings.read() }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val filter = IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https")
            addDataAuthority("github.com", null)
            addDataPath("/shresthashim/suna/releases/latest", PatternMatcher.PATTERN_LITERAL)
        }
        val monitor = instrumentation.addMonitor(filter, Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true)
        try {
            runBlocking {
                app.settings.set(Pref.welcomed, true)
                app.settings.set(Pref.online, false)
            }
            screen.activityRule.scenario.onActivity {
                ViewModelProvider(it)[Model::class.java].go(Page.Settings)
            }
            waitFor(hasText("About Suna"))
            screen.onNodeWithText("About Suna").performScrollTo().performClick()
            screen.onNodeWithText("YouTube Music and Audius", substring = true).assertIsDisplayed()
            val link = screen.onNodeWithText("Latest release on GitHub").performScrollTo().assertIsDisplayed()
            assertEquals(0, monitor.hits)
            link.performClick()
            assertEquals(1, monitor.hits)
            assertFalse(runBlocking { app.settings.read()[Pref.online] })
        } finally {
            instrumentation.removeMonitor(monitor)
            runBlocking {
                app.settings.set(Pref.welcomed, options[Pref.welcomed])
                app.settings.set(Pref.online, options[Pref.online])
            }
        }
    }

    @Test fun onboardingSearchPlaybackAndPlaylist() {
        val app = screen.activity.application as Suna
        val media = TestMedia()
        try {
            val nameOnDisk = "Suna-Navigation-" + System.nanoTime() + ".mp4"
            val uri = media.asset(nameOnDisk, "video/mp4", "fixture.mp4")
            runBlocking { app.settings.set(Pref.welcomed, false) }
            val home = hasText("Skip for now") or hasText("Go to Home")
            waitFor(home)
            screen.onNodeWithText("Choose a folder").assertHasClickAction().assertIsDisplayed()
            screen.onNode(home).performClick()
            grantMediaAccess(video = true)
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
            // Keep the 12-second fixture playing while slower emulators change activities and surfaces.
            val player = checkNotNull(app.engine.value).player
            val previousRepeat = screen.runOnUiThread {
                player.repeatMode.also { player.repeatMode = Player.REPEAT_MODE_ONE }
            }
            try {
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
            } finally {
                screen.runOnUiThread { player.repeatMode = previousRepeat }
            }
            waitFor(hasContentDescription("Minimize player"))
            checkReturnToWatch(app)
            screen.onNodeWithContentDescription("Equalizer").performClick()
            waitFor(hasText("Audio processing"))
            // Like Online, the sound screen has the mini player but no bottom navigation.
            // Trigger a real snackbar, check separation, then open the player while it is visible.
            val mini = screen.onNode(hasText(name) and hasClickAction())
            mini.assertIsDisplayed()
            screen.runOnUiThread { app.catalog.report("Playing next") }
            waitFor(hasText("Playing next"))
            val message = screen.onNodeWithText("Playing next").assertIsDisplayed()
            assertTrue("A confirmation covered the mini player",
                message.fetchSemanticsNode().boundsInRoot.bottom <= mini.fetchSemanticsNode().boundsInRoot.top)
            mini.performClick()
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
            // Removing the only test file should leave a recoverable playlist.
            screen.runOnUiThread { app.engine.value?.player?.pause() }
            media.remove(uri)
            app.catalog.scan(force = true)
            waitFor(hasText("Recordings unavailable"))
            screen.onNodeWithText("Manage library").assertHasClickAction()
            assertEquals(1, runBlocking { app.catalog.dao.members(mix.id).size })
        } finally {
            screen.runOnUiThread { app.engine.value?.player?.pause() }
            media.close()
        }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun checkReturnToWatch(app: Suna) {
        val engine = checkNotNull(app.engine.value)
        val player = engine.player
        // Register from the UI, then cancel from instrumentation, as during a screen teardown.
        runBlocking {
            val observer = screen.runOnUiThread {
                launch(Dispatchers.Unconfined) { PresentationState().observeOnMain(player) }
            }
            assertTrue(observer.isActive)
            observer.cancelAndJoin()
        }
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
