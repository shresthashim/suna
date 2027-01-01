package com.suna.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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
}
