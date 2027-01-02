package com.suna.player

import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.design.Artwork
import com.suna.player.design.SunaTheme
import com.suna.player.playback.*
import com.suna.player.ui.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class AutoplayTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()
    private val app get() = screen.activity.application as Suna

    private val checkAlbumArt get() = android.os.Build.VERSION.SDK_INT == 34

    private suspend fun fixtures(media: TestMedia, app: Suna, varying: Boolean = false): List<Item> {
        grantMediaAccess()
        val bytes = 22 * 16_000
        val wave = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(bytes).array()
        if (varying) {
            // Alternating test pulses, with a distinct amplitude in each time window.
            val samples = ByteBuffer.wrap(wave).order(ByteOrder.LITTLE_ENDIAN)
            repeat(bytes / 2) { frame ->
                val level = 600 + ((frame / 1800) * 7919 % 24000)
                samples.putShort(44 + frame * 2, (if (frame % 2 == 0) level else -level).toShort())
            }
        }
        val names = listOf("Amber Light", "Morning Rain", "Silver Sky")
        val files = names.map { title ->
            val withCover = varying && checkAlbumArt && title == names.first()
            val file = "Suna-Autoplay-" + System.nanoTime() + if (withCover) ".m4a" else ".wav"
            if (withCover) media.asset(file, "audio/mp4", "player.m4a")
            else media.create(file, "audio/wav") { it.write(wave) }
            file to title
        }
        app.catalog.indexer.scan(app.settings.read(), force = true)
        val library = app.catalog.snapshot().items
        return files.map { (file, title) ->
            val found = library.single { it.media.file == file }
            val mark = Mark(found.uri, title = title, artist = "Mira", album = "Suna after dark")
            app.catalog.dao.save(mark)
            found.copy(mark = mark)
        }
    }

    private suspend fun Engine.await(condition: (Transport) -> Boolean) = withTimeout(15_000) {
        transport.first(condition)
    }

    @Test fun waveformScrubsLyricsFollowAndBothPlayersRespondToSwipes() {
        val app = app
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val link = screen.runOnUiThread { SessionLink(app) }
        val media = TestMedia()
        try {
            val songs = runBlocking {
                app.settings.set(Pref.autoplay, false)
                app.settings.set(Pref.gestures, true)
                app.settings.set(Pref.online, false)
                fixtures(media, app, varying = true).also { songs ->
                    if (checkAlbumArt) {
                        val art = Artwork.get(app, songs.first(), null, 1024)
                        assertEquals(640, art.bitmap?.width)
                        val tint = checkNotNull(art.tint)
                        assertTrue(tint.red > tint.blue)
                    }
                    val sample = listOf("Dawn at the window", "Clouds drift apart", "A line of gold",
                        "Across the roofs", "Out past the towers", "The valley glows", "One quiet hour",
                        "Before we go", "The hill road bends", "Above the river", "The sky turns pink",
                        "Lights on the hillside", "The first bus climbs", "You take the window", "I keep the time",
                        "We watch the rooftops", "Rise into the light", "The road runs east", "Beyond the pines",
                        "A distant bell", "The morning train", "And home again")
                    app.catalog.dao.save(Sidecar(songs.first().uri, sample.indices.joinToString("\n") {
                        "[00:${it.toString().padStart(2, '0')}.00]${sample[it]}"
                    }))
                }
            }
            val engine = runBlocking {
                val engine = withTimeout(10_000) { app.engine.filterNotNull().first() }
                engine.awaitRestored()
                withContext(Dispatchers.Main) {
                    model.foreground(true)
                    engine.player.repeatMode = Player.REPEAT_MODE_OFF
                    engine.play(songs, 0, start = 0)
                }
                engine.await { it.playing && it.current == songs.first() }
                engine
            }
            screen.runOnUiThread { model.go(Page.Player) }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            when (model.route.page) {
                                Page.Player -> NowPlaying()
                                Page.Lyrics -> Box(Modifier.systemBarsPadding()) { LyricsScreen() }
                                else -> Column(Modifier.systemBarsPadding()) {
                                    Spacer(Modifier.weight(1f))
                                    MiniPlayer()
                                }
                            }
                        }
                    }
                }
            }
            screen.waitUntil(12_000) { engine.pipeline.waveform.visible && engine.clock.value.duration > 20_000 }
            screen.runOnIdle { engine.seek(0) }
            screen.waitUntil(12_000) {
                engine.pipeline.waveform.peaks(songs.first().uri)?.let { peaks ->
                    (0 until peaks.length()).count { peaks[it] > 0 } >= 12
                } == true
            }
            screen.runOnIdle { engine.player.pause() }
            val wave = screen.onNodeWithContentDescription("Playback position")
            wave.assertIsDisplayed().performTouchInput { click(center) }
            screen.waitUntil(5_000) { engine.clock.value.position in 10_500..11_500 }
            wave.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(.75f) }
            screen.waitUntil(5_000) { engine.clock.value.position in 16_100..16_900 }
            screen.onRoot().captureFixture("waveform")
            screen.onNodeWithContentDescription("Lyrics").performScrollTo().performClick()
            screen.waitUntil(10_000) { screen.onAllNodesWithText("Rise into the light").fetchSemanticsNodes().isNotEmpty() }
            screen.onNodeWithText("Rise into the light").assertIsDisplayed().assertIsSelected()
            screen.onRoot().captureFixture("lyrics")
            screen.onNodeWithText("The road runs east").assertIsDisplayed().performClick()
            screen.waitUntil(5_000) { engine.clock.value.position == 17_000L }
            screen.onNodeWithText("The road runs east").assertIsSelected()
            screen.runOnIdle { model.back() }
            val stage = screen.onNodeWithContentDescription("Album artwork")
            stage.performTouchInput { swipeLeft() }
            screen.waitUntil(5_000) { model.current?.uri == songs[1].uri }
            screen.runOnIdle { engine.seek(5000) }
            stage.performTouchInput { swipeRight() }
            screen.waitUntil(5_000) { model.current?.uri == songs[0].uri }
            stage.performTouchInput { swipeDown() }
            screen.waitUntil(5_000) { model.route.page == Page.Home && !engine.pipeline.waveform.visible }
            val mini = screen.onNode(hasText(songs.first().title) and hasClickAction())
            mini.performTouchInput { swipeLeft() }
            screen.waitUntil(5_000) { model.current?.uri == songs[1].uri }
            screen.onNode(hasText(songs[1].title) and hasClickAction()).performTouchInput {
                swipe(center, center.copy(y = center.y - 100.dp.toPx()))
            }
            screen.waitUntil(5_000) { model.route.page == Page.Player && engine.pipeline.waveform.visible }
            screen.runOnIdle {
                model.foreground(false)
                assertFalse(engine.pipeline.waveform.visible)
            }
        } finally {
            screen.runOnUiThread { model.foreground(false) }
            runBlocking { app.settings.set(Pref.gestures, initial[Pref.gestures]) }
            cleanUp(app, initial, link, media)
        }
    }


    @Test fun homeSuggestionsWorkOfflineAndCanBeHidden() {
        val app = app
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val media = TestMedia()
        try {
            val label = "Recommended songs"
            val tracks = runBlocking {
                app.settings.set(Pref.online, false)
                app.settings.set(Pref.homeHidden, homeSections.toSet() - label)
                fixtures(media, app)
            }
            screen.waitUntil(10_000) {
                model.options[Pref.homeHidden].size == homeSections.size - 1 &&
                    tracks.all { model.library.byId[it.uri]?.title == it.title }
            }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) { Box(Modifier.systemBarsPadding()) { Home(false) } }
                    }
                }
            }
            val home = screen.onNode(hasScrollAction() and hasAnyDescendant(hasContentDescription("Settings")))
            home.performScrollToNode(hasText(label))
            screen.onNodeWithText(label).assertIsDisplayed().performClick()
            screen.runOnIdle {
                assertEquals(Page.Collection, model.route.page)
                assertEquals(label, model.route.title)
                assertFalse(model.options[Pref.online])
                model.toggle(Pref.homeHidden, label)
            }
            screen.waitUntil(8_000) { model.options[Pref.homeHidden].contains(label) }
            screen.waitUntil(8_000) { screen.onAllNodesWithText(label).fetchSemanticsNodes().isEmpty() }
        } finally {
            media.close()
            runBlocking {
                app.settings.set(Pref.homeHidden, initial[Pref.homeHidden])
                app.settings.set(Pref.online, initial[Pref.online])
                app.catalog.indexer.scan(initial, change = true)
            }
        }
    }

    @Test fun naturalTransitionsKeepPlayingAndOnlyPlayedSongsEnterTheCheckpoint() {
        val app = app
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val link = screen.runOnUiThread { SessionLink(app) }
        val media = TestMedia()
        try {
            val engine = runBlocking {
                app.settings.set(Pref.autoplay, false)
                app.settings.set(Pref.online, false)
                val songs = fixtures(media, app)
                val engine = withTimeout(10_000) { app.engine.filterNotNull().first() }
                engine.awaitRestored()
                withContext(Dispatchers.Main) {
                    engine.player.repeatMode = Player.REPEAT_MODE_OFF
                    engine.play(listOf(songs.first()), 0, start = 0)
                }
                engine.await { it.playing && it.current == songs.first() }
                engine
            }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            Box(Modifier.systemBarsPadding()) { QueueScreen() }
                        }
                    }
                }
            }
            screen.onNodeWithText("Infinite autoplay").assertIsOff().performClick()
            screen.waitUntil(12_000) { model.state.queue.size == 2 && engine.autoplayStatus.value == AutoplayStatus.Ready }
            screen.onNodeWithText("Infinite autoplay").assertIsOn()
            screen.onNodeWithText("Autoplay · Mira").assertIsDisplayed()
            screen.onRoot().captureFixture("autoplay")
            runBlocking {
                val saved = app.playbackWriter.readPlayback(app.catalog.dao::savedPlayback)
                assertEquals(1, saved?.rows?.size)
                repeat(2) { count ->
                    val before = engine.transport.value
                    withContext(Dispatchers.Main) { engine.seek(21_200) }
                    val after = engine.await { it.playing && it.index == count + 1 && it.queue.size == count + 3 }
                    assertEquals(before.queue.last(), after.current)
                }
                val queue = engine.transport.value.queue
                assertEquals(3, queue.take(3).map(Item::uri).distinct().size)
                assertFalse(queue.any(Item::online))
                assertEquals(3, app.playbackWriter.readPlayback(app.catalog.dao::savedPlayback)?.rows?.size)
            }
            screen.onNodeWithText("Infinite autoplay").performClick()
            screen.waitUntil(8_000) { model.state.queue.size == 3 && !model.options[Pref.autoplay] }
            assertTrue(engine.transport.value.playing)
        } finally {
            cleanUp(app, initial, link, media)
        }
    }

    @Test fun shuffleRepeatSleepLoopAndManualAdditionsTakePrecedence() {
        val app = app
        val initial = runBlocking { app.settings.read() }
        val link = screen.runOnUiThread { SessionLink(app) }
        val media = TestMedia()
        try {
            runBlocking {
                app.settings.set(Pref.autoplay, true)
                val songs = fixtures(media, app)
                val engine = withTimeout(10_000) { app.engine.filterNotNull().first() }
                engine.awaitRestored()
                val player = engine.player
                withContext(Dispatchers.Main) {
                    player.repeatMode = Player.REPEAT_MODE_OFF
                    engine.play(songs.take(2), 0, shuffle = true, start = 0)
                }
                val initialQueue = engine.await { it.playing && it.shuffle && it.queue.size == 2 }
                withContext(Dispatchers.Main) { engine.next() }
                val extended = engine.await { it.playing && it.queue.size == 3 }
                assertEquals(initialQueue.order + 2, extended.order)
                assertEquals(songs.last().uri, extended.queue.last().uri)
                withContext(Dispatchers.Main) { engine.loop() }
                engine.await { it.queue.size == 2 }
                withContext(Dispatchers.Main) {
                    player.repeatMode = Player.REPEAT_MODE_ALL
                    engine.sleep(null, end = true)
                    engine.jump(initialQueue.order.last())
                    engine.play(songs.take(1), 0, start = 0)
                }
                engine.await { it.playing && it.queue.size == 1 && it.loopA == null && it.endOfTrack }
                withContext(Dispatchers.Main) { engine.sleep(null) }
                engine.await { !it.endOfTrack && it.repeat == Player.REPEAT_MODE_ALL }
                withContext(Dispatchers.Main) { player.repeatMode = Player.REPEAT_MODE_OFF }
                val offered = engine.await { it.queue.size == 2 }.queue.last()
                val manual = songs.first { it.uri != offered.uri && it.uri != songs.first().uri }
                withContext(Dispatchers.Main) { engine.enqueue(listOf(manual), next = true) }
                engine.await { it.queue == listOf(songs.first(), manual) }
                withContext(Dispatchers.Main) { engine.next() }
                engine.await { it.playing && it.current == manual && it.queue.size == 3 }
                withContext(Dispatchers.Main) { engine.sleep(null, end = true) }
                engine.await { it.queue.size == 2 && it.endOfTrack }
                withContext(Dispatchers.Main) { engine.seek(21_200) }
                // Seeking can publish a transient buffering event with isPlaying=false.
                // Wait for the one-shot timer itself to clear before inspecting the player.
                val stopped = engine.await { !it.endOfTrack && !it.showPause }
                assertEquals(manual, stopped.current)
                assertEquals(listOf(songs.first(), manual), stopped.queue)
                withContext(Dispatchers.Main) {
                    assertFalse(player.playWhenReady)
                    assertFalse(player.isPlaying)
                    assertEquals(1f, player.volume, .01f)
                }
            }
        } finally {
            cleanUp(app, initial, link, media)
        }
    }

    @Test fun longAutoplaySessionKeepsManualDuplicatesAndRespectsRemovingASuggestion() {
        val app = app
        val initial = runBlocking { app.settings.read() }
        val link = screen.runOnUiThread { SessionLink(app) }
        val media = TestMedia()
        try {
            runBlocking {
                app.settings.set(Pref.autoplay, true)
                val songs = fixtures(media, app)
                val engine = withTimeout(10_000) { app.engine.filterNotNull().first() }
                engine.awaitRestored()
                // Identical manual entries must stay in place as old generated occurrences expire.
                val manual = listOf(songs.first(), songs.first())
                withContext(Dispatchers.Main) {
                    engine.player.repeatMode = Player.REPEAT_MODE_OFF
                    engine.play(manual, 1, start = 0)
                }
                val ready = engine.transport.combine(engine.autoplayStatus) { state, status ->
                    state.takeIf { it.playing && status == AutoplayStatus.Ready && it.index == it.queue.lastIndex - 1 }
                }.filterNotNull()
                withTimeout(90_000) {
                    var queue = ready.first { it.current == songs.first() }
                    repeat(AUTOPLAY_HISTORY + 3) { index ->
                        val expected = queue.queue.last()
                        assertNotEquals(queue.current?.uri, expected.uri)
                        withContext(Dispatchers.Main) { engine.next() }
                        queue = ready.first { it.current?.uri == expected.uri }
                        assertEquals(manual, queue.queue.take(2))
                        assertEquals(manual.size + minOf(index + 1, AUTOPLAY_HISTORY) + 1, queue.queue.size)
                    }
                    withContext(Dispatchers.Main) { engine.player.removeMediaItem(queue.queue.lastIndex) }
                    engine.autoplayStatus.first { it == AutoplayStatus.Dismissed }
                    withContext(Dispatchers.Main) { engine.player.pause() }
                    engine.await { !it.playing }
                    withContext(Dispatchers.Main) { engine.toggle() }
                    engine.await { it.playing }
                    withContext(Dispatchers.Main) {
                        assertFalse(engine.player.hasNextMediaItem())
                        assertEquals(AutoplayStatus.Dismissed, engine.autoplayStatus.value)
                        assertEquals(manual.size + AUTOPLAY_HISTORY, engine.player.mediaItemCount)
                    }
                }
            }
        } finally {
            cleanUp(app, initial, link, media)
        }
    }

    private fun cleanUp(app: Suna, initial: Options, link: SessionLink, media: TestMedia) {
        screen.runOnUiThread {
            app.engine.value?.let {
                it.player.pause()
                it.sleep(null)
                it.player.repeatMode = Player.REPEAT_MODE_OFF
                it.player.shuffleModeEnabled = false
                it.player.clearMediaItems()
            }
            link.close()
        }
        media.close()
        runBlocking {
            app.settings.set(Pref.autoplay, initial[Pref.autoplay])
            app.settings.set(Pref.online, initial[Pref.online])
            app.catalog.indexer.scan(initial, change = true)
        }
    }
}
