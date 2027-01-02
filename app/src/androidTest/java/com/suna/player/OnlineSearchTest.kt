package com.suna.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.design.SunaTheme
import com.suna.player.online.Discovery
import com.suna.player.online.OnlineMix
import com.suna.player.online.OnlinePage
import com.suna.player.online.Scope
import com.suna.player.online.SongLanguage
import com.suna.player.ui.DiscoverFeed
import com.suna.player.ui.DiscoverScreen
import com.suna.player.ui.Page
import com.suna.player.ui.LocalModel
import com.suna.player.ui.Model
import com.suna.player.ui.OnlineScreen
import com.suna.player.ui.OnlineSearch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnlineSearchTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()

    @Test fun discoverMixesRememberedLanguagesWithoutFetchingOnEveryTab() {
        val app = screen.activity.application as Suna
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val calls = mutableListOf<Discovery>()
        val largeType = mutableStateOf(false)
        val feed = DiscoverFeed(screen.activity.lifecycleScope, { app.onlineEnabled }, {}, { target, _, _ ->
            calls += target
            val (prefix, titles) = when (target) {
                SongLanguage.Nepali.search -> "ne" to listOf("सुनको घाम", "Patan at dusk", "Himal ko Hawa")
                SongLanguage.English.search -> "en" to listOf("Amber Light", "After the Rain", "Overland")
                SongLanguage.Hindi.search -> "hi" to listOf("Aasmaan", "Baadal", "Savera")
                else -> error("Unexpected request")
            }
            val artists = listOf("Mira", "Anil", "Tara")
            OnlinePage(titles.mapIndexed { i, title ->
                youtubeResult(prefix + "Discover" + i, title, artists[i], "", 185, null)!!.copy(cover = null)
            })
        })
        try {
            runBlocking {
                app.settings.set(Pref.languages, emptySet())
                app.settings.set(Pref.online, true)
            }
            screen.runOnIdle { model.go(Page.Online) }
            screen.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalModel provides model, LocalDensity provides
                    if (largeType.value) Density(density.density, 2f) else density) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            androidx.compose.foundation.layout.Box(Modifier.systemBarsPadding()) {
                                if (model.route.page == Page.Discover) DiscoverScreen(feed)
                                else OnlineScreen(feed = feed)
                            }
                        }
                    }
                }
            }
            screen.waitUntil(8_000) { model.options[Pref.online] && model.options[Pref.languages].isEmpty() }
            screen.onNodeWithText("Discover").performScrollTo().assertIsDisplayed()
            screen.onRoot().captureFixture("online-library")
            screen.runOnIdle { assertEquals(0, calls.size) }
            screen.onNodeWithText("Discover").performClick()
            screen.waitUntil(8_000) { screen.onAllNodesWithText("Play all").fetchSemanticsNodes().isNotEmpty() }
            screen.onNodeWithText("For you").assertIsSelected()
            screen.onRoot().captureFixture("discover")
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                screen.onNodeWithContentDescription("Download mix").performClick()
                screen.onNodeWithText("Queue 6").assertIsDisplayed()
                screen.onNodeWithText("Cancel").performClick()
                screen.runOnIdle { assertEquals(0, app.downloads.entries.value.count { !it.finished }) }
            }
            screen.onNodeWithText("Nepali").performClick()
            screen.waitUntil(8_000) { screen.onAllNodesWithText("सुनको घाम").fetchSemanticsNodes().isNotEmpty() }
            screen.onNodeWithContentDescription("Download सुनको घाम").assertExists()
            screen.onNodeWithText("English").performClick()
            screen.waitUntil(8_000) { screen.onAllNodesWithText("Amber Light").fetchSemanticsNodes().isNotEmpty() }
            screen.onNodeWithText("सुनको घाम").assertDoesNotExist()
            screen.onNodeWithText("For you").performClick()
            screen.onNodeWithText("Languages").performClick()
            screen.onNodeWithText("Hindi").performScrollTo().performClick().assertIsOn()
            screen.onNodeWithText("Punjabi").assertIsNotEnabled()
            screen.onNode(isDialog()).captureFixture("languages")
            screen.onNodeWithText("Apply").performClick()
            screen.waitUntil(8_000) {
                model.options[Pref.languages] == setOf("hi", "ne", "en") && feed.pending.isEmpty()
            }
            screen.runOnIdle {
                assertEquals(listOf(SongLanguage.Nepali.search, SongLanguage.English.search, SongLanguage.Hindi.search), calls)
            }
            screen.onNodeWithContentDescription("Back").performClick()
            screen.onNodeWithText("Discover").performScrollTo().performClick()
            screen.onNodeWithText("Hindi").performScrollTo().performClick()
            screen.waitUntil(8_000) { screen.onAllNodesWithText("Baadal").fetchSemanticsNodes().isNotEmpty() }
            screen.runOnIdle {
                assertEquals(3, calls.size)
                largeType.value = true
            }
            screen.onNodeWithText("Languages").assertIsDisplayed().performClick()
            val inPicker = hasAnyAncestor(isDialog())
            val picker = screen.onNode(hasScrollAction() and inPicker)
            picker.performScrollToNode(hasText("Hindi"))
            screen.onNode(hasText("Hindi") and inPicker).assertIsOn().performClick().assertIsOff()
            picker.performScrollToNode(hasText("German"))
            screen.onNode(hasText("German") and inPicker).assertIsDisplayed().performClick().assertIsOn()
            screen.onNodeWithText("Cancel").assertIsDisplayed().performClick()
            screen.runOnIdle {
                assertEquals(setOf("hi", "ne", "en"), model.options[Pref.languages])
                assertEquals(3, calls.size)
            }
        } finally {
            screen.runOnUiThread { feed.clear() }
            runBlocking {
                app.settings.set(Pref.languages, initial[Pref.languages])
                app.settings.set(Pref.online, initial[Pref.online])
            }
        }
    }

    @Test fun songsAlbumsAndBackUseTwoRequestsUntilExplicitRefresh() {
        val app = screen.activity.application as Suna
        val initial = runBlocking { app.settings.read()[Pref.online] }
        val calls = mutableListOf<Discovery.Search>()
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val search = OnlineSearch(app.music, app.catalog, screen.activity.lifecycleScope) { target, _, _ ->
            val request = target as Discovery.Search
            calls += request
            if (request.scope == Scope.Albums) {
                OnlinePage(lists = listOf(OnlineMix("album", "Blue hour", "Mira", 8, album = true)))
            } else {
                // Fictional records with no remote artwork. The test never requests a media stream.
                val entries = listOf("Morning rain", "Night train", "Fog over Patan").mapIndexed { i, title ->
                    youtubeResult("testSong00$i", title, "Mira", "Blue hour", 128, null)!!.copy(cover = null)
                }
                OnlinePage(songs = entries)
            }
        }
        try {
            runBlocking {
                app.settings.set(Pref.online, true)
                withTimeout(8_000) { app.settings.values.first { it?.get(Pref.online) == true } }
            }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            androidx.compose.foundation.layout.Box(Modifier.systemBarsPadding()) { OnlineScreen(search) }
                        }
                    }
                }
            }
            screen.waitUntil(8_000) { screen.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            screen.onNode(hasSetTextAction()).performTextInput("  Rain  ")
            screen.onNode(hasSetTextAction()).performImeAction()
            screen.onNodeWithText("Morning rain").assertIsDisplayed()
            screen.onNodeWithText("Albums").performScrollTo().performClick()
            screen.onNodeWithText("Blue hour").assertIsDisplayed()
            screen.onNodeWithText("Songs").performScrollTo().performClick()
            screen.onNodeWithText("Morning rain").assertIsDisplayed()
            val key = Discovery.Search("Rain", Scope.Songs, Provider.YouTube)
            screen.runOnIdle { assertEquals(listOf(key, key.copy(scope = Scope.Albums)), calls) }
            screen.onNodeWithContentDescription("Refresh search results").performClick()
            screen.onNodeWithText("Morning rain").assertIsDisplayed()
            screen.runOnIdle { assertEquals(listOf(key, key.copy(scope = Scope.Albums), key), calls) }
            screen.onRoot().captureFixture("online-search")
            screen.onNodeWithText("Audius").performClick()
            screen.onNodeWithText("Morning rain").assertDoesNotExist()
            screen.onNodeWithText("YouTube Music").performClick()
            screen.runOnIdle { assertEquals(3, calls.size) }
            screen.onNodeWithContentDescription("Search online").performClick()
            screen.onNodeWithText("Morning rain").assertIsDisplayed()
            screen.runOnIdle { assertEquals(3, calls.size) }
            screen.onNodeWithContentDescription("Clear online search").performClick()
            screen.onNode(hasSetTextAction()).performTextInput("Rain")
            screen.onNode(hasSetTextAction()).performImeAction()
            screen.onNodeWithText("Morning rain").assertIsDisplayed()
            screen.runOnIdle { assertEquals(4, calls.size) }
        } finally {
            screen.runOnUiThread { search.disable() }
            runBlocking { app.settings.set(Pref.online, initial) }
        }
    }

    @Test fun scrollingAppendsWithoutRetypingAndMoodChangesUseIndependentPages() {
        val app = screen.activity.application as Suna
        val initial = runBlocking { app.settings.read()[Pref.online] }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val requests = mutableListOf<Pair<String, String?>>()
        val feed = DiscoverFeed(screen.activity.lifecycleScope, { app.onlineEnabled }, {}, { query, start, token ->
            val phrase = (query as Discovery.Search).text
            requests += phrase to token
            val mood = "chill" in phrase
            OnlinePage(List(24) { n ->
                val num = start + n
                val title = if (mood) "Quiet lake $num" else "Sunrise $num"
                youtubeResult(num.toString().padStart(11, '0'), title, "Band $n", "", 160, null)!!.copy(cover = null)
            }, more = start == 0, continuation = if (start == 0) "second" else null)
        })
        try {
            runBlocking {
                app.settings.set(Pref.online, true)
                withTimeout(8_000) { app.settings.values.first { it?.get(Pref.online) == true } }
            }
            screen.runOnUiThread { feed.open(setOf("ne")) }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            androidx.compose.foundation.layout.Box(Modifier.systemBarsPadding()) { DiscoverScreen(feed) }
                        }
                    }
                }
            }
            screen.waitUntil(8_000) { screen.onAllNodesWithText("Play all").fetchSemanticsNodes().isNotEmpty() }
            val list = screen.onNode(hasScrollToIndexAction())
            list.performScrollToIndex(23)
            screen.waitUntil(8_000) { feed.pages[SongLanguage.Nepali]?.size == 48 }
            screen.waitForIdle()
            list.performScrollToIndex(40)
            screen.onRoot().captureFixture("more-songs")
            list.performScrollToIndex(0)
            screen.onNodeWithText("Chill").performScrollTo().performClick()
            screen.waitUntil(8_000) {
                screen.onAllNodesWithText("Quiet lake", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            screen.onNodeWithText("Chill").assertIsSelected()
            screen.onRoot().captureFixture("mood")
            screen.runOnIdle {
                assertEquals(listOf("Nepali songs" to null, "Nepali songs" to "second",
                    "Nepali chill songs" to null), requests)
            }
        } finally {
            screen.runOnUiThread { feed.clear() }
            runBlocking { app.settings.set(Pref.online, initial) }
        }
    }

    @Test fun onlineDailyPicksLoadOnlyAfterATapAndReuseTheirDiscoverPool() {
        val app = screen.activity.application as Suna
        val original = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val requests = mutableListOf<Discovery>()
        val ready = kotlinx.coroutines.CompletableDeferred<Unit>()
        val inputs = listOf("Amber Light", "Lakeside", "Between houses", "The orchard", "Evening walk")
        val feed = DiscoverFeed(screen.activity.lifecycleScope, { app.onlineEnabled }, {}, { request, _, _ ->
            requests += request
            ready.await()
            OnlinePage(inputs.mapIndexed { i, title ->
                youtubeResult("dailyTrack$i", title, "Mira", "", 145, null)!!.copy(cover = null)
            })
        })
        try {
            runBlocking {
                app.settings.set(Pref.languages, setOf("ne"))
                app.settings.set(Pref.online, true)
            }
            screen.waitUntil(8_000) { model.options[Pref.online] && model.options[Pref.languages] == setOf("ne") }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            androidx.compose.foundation.layout.Box(Modifier.systemBarsPadding()) {
                                if (model.route.page == Page.Daily) com.suna.player.ui.MadeForYou(model.route.key, feed = feed)
                                else OnlineScreen(feed = feed)
                            }
                        }
                    }
                }
            }
            screen.onNodeWithText("Made for You").assertIsDisplayed()
            screen.runOnIdle { assertEquals(emptyList<Discovery>(), requests) }
            screen.onNodeWithText("Made for You").performClick()
            screen.onNodeWithContentDescription("Making your daily mix…").assertIsDisplayed()
            screen.onRoot().captureFixture("daily-loading")
            ready.complete(Unit)
            screen.waitUntil(8_000) {
                screen.onAllNodesWithContentDescription("Download Amber Light").fetchSemanticsNodes().isNotEmpty()
            }
            screen.onRoot().captureFixture("daily-online")
            screen.onNodeWithContentDescription("Back").performClick()
            screen.onNodeWithText("Made for You").performClick()
            screen.waitUntil(8_000) { screen.onAllNodesWithText("Amber Light").fetchSemanticsNodes().isNotEmpty() }
            screen.runOnIdle { assertEquals(listOf(SongLanguage.Nepali.search), requests) }
        } finally {
            ready.complete(Unit)
            screen.runOnUiThread { feed.clear() }
            runBlocking {
                app.settings.set(Pref.languages, original[Pref.languages])
                app.settings.set(Pref.online, original[Pref.online])
            }
        }
    }

    @Test fun dailyStationSwitchesBetweenFamiliarAndUnheardMusic() {
        val app = screen.activity.application as Suna
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val tracks = listOf("River stones", "Dawn lights", "Kite season", "Bloom", "Hilltop", "Jasmine").mapIndexed { n, title ->
            val media = Media("content://test/$n", "device", "$title.flac", "Music", false,
                artist = if (n % 2 == 0) "Mira" else "Anil", duration = 128000)
            Item(media, Mark(media.uri, favorite = n <= 1))
        }
        screen.setContent {
            CompositionLocalProvider(LocalModel provides model) {
                SunaTheme(model.options) {
                    Surface(Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Box(Modifier.systemBarsPadding()) {
                            com.suna.player.ui.MadeForYou("", tracks)
                        }
                    }
                }
            }
        }
        screen.waitUntil(8_000) { screen.onAllNodesWithText("Play all").fetchSemanticsNodes().isNotEmpty() }
        screen.onRoot().captureFixture("made-for-you")
        screen.onNodeWithText("On repeat").performScrollTo().performClick()
        screen.onNodeWithText("River stones").assertIsDisplayed()
        screen.onNodeWithText("Kite season").assertDoesNotExist()
        screen.onNodeWithText("Deep cuts").performScrollTo().performClick()
        screen.onNodeWithText("River stones").assertDoesNotExist()
        screen.onNodeWithText("Save playlist").performScrollTo().assertHasClickAction()
        assertEquals(app, model.app)
    }
}
