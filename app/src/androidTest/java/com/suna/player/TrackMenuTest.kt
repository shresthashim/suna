package com.suna.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.datastore.preferences.core.preferencesOf
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.design.SunaTheme
import com.suna.player.data.youtubeResult
import com.suna.player.data.Options
import com.suna.player.data.Pref
import com.suna.player.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrackMenuTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()

    @Test fun longMenuKeepsContextAndDismissesFromTheHeaderOrTheTopOfTheList() {
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val song = youtubeResult("onlineSong1", "Amber light", "Mira", "Morning", 200, null)!!.item
        screen.setContent {
            CompositionLocalProvider(LocalModel provides model) {
                SunaTheme(model.options) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.systemBarsPadding()) { TrackRow(song) {} }
                        if (model.panel != null) Panels()
                    }
                }
            }
        }
        screen.waitUntil(8_000) { model.loaded }
        // Show the online menu without changing the application's network permission gate.
        screen.runOnIdle { model.options = Options(preferencesOf(Pref.online.key to true)) }
        val open = screen.onNodeWithContentDescription("Options for Amber light")
        val header = screen.onNodeWithContentDescription("Favorite")
        val first = screen.onNodeWithText("Download audio")
        val last = screen.onNodeWithText("Share song link")
        open.performClick()
        first.assertIsDisplayed()
        screen.onNodeWithText("Audius", substring = true).assertDoesNotExist()
        val screenHeight = screen.activity.resources.displayMetrics.heightPixels.toFloat()
        val top = header.fetchSemanticsNode().boundsInWindow.top
        assertTrue("The menu obscures the whole window", top > screenHeight * .15f)
        screen.onNode(isDialog()).captureFixture("track-menu")
        last.performScrollTo().assertIsDisplayed()
        assertEquals(top, header.assertIsDisplayed().fetchSemanticsNode().boundsInWindow.top, 1f)
        header.performTouchInput { swipe(center, center + Offset(0f, screenHeight * .42f), 200) }
        screen.waitUntil(5_000) { model.panel == null }
        open.performClick()
        first.assertIsDisplayed()
        screen.onNode(hasScrollAction() and hasAnyDescendant(hasText("Play next"))).performTouchInput {
            swipe(Offset(centerX, height * .08f), Offset(centerX, height * .88f), 190)
        }
        screen.waitUntil(5_000) { model.panel == null }
        open.assertIsDisplayed()
    }
}
