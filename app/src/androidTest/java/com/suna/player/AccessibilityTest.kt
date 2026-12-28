package com.suna.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.Pref
import com.suna.player.playback.Sound
import com.suna.player.ui.Model
import com.suna.player.ui.Page
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()

    @Test fun bandScrollingIsIndependentOfGainAndSupportsRangeActions() {
        val app = screen.activity.application as Suna
        val original = runBlocking { app.settings.read() }
        try {
            runBlocking {
                app.settings.set(Pref.welcomed, true)
                app.settings.set(Pref.sound, Sound().pack())
            }
            screen.activityRule.scenario.onActivity {
                ViewModelProvider(it)[Model::class.java].go(Page.Sound)
            }
            val hz = "250 hertz"
            screen.waitUntil(8000) { screen.onAllNodesWithContentDescription(hz).fetchSemanticsNodes().isNotEmpty() }
            val band = screen.onNodeWithContentDescription(hz)
            band.performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            band.performTouchInput {
                val from = Offset(center.x, height * .25f)
                swipe(from, from - Offset(96.dp.toPx(), 0f), durationMillis = 380)
            }
            screen.waitForIdle()
            assertFalse(Sound.parse(runBlocking { app.settings.read() }[Pref.sound]).enabled)
            band.performScrollTo()
            band.performSemanticsAction(SemanticsActions.SetProgress) { action -> assertTrue(action(3f)) }
            screen.waitUntil(4000) {
                Sound.parse(app.settings.values.value!![Pref.sound]).bands[2] == 3
            }
            val range = band.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(3f, range.current, 0f)
            assertEquals(-8f..8f, range.range)
            assertEquals("3 decibels", band.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
            band.performTouchInput { swipe(center, Offset(center.x, height * .8f), durationMillis = 300) }
            screen.waitUntil(4000) { Sound.parse(app.settings.values.value!![Pref.sound]).bands[2] < 0 }
            screen.onNodeWithContentDescription("Reset equalizer").assertHasClickAction().performClick()
            screen.waitUntil(4000) { !Sound.parse(app.settings.values.value!![Pref.sound]).enabled }
        } finally {
            runBlocking {
                app.settings.set(Pref.sound, original[Pref.sound])
                app.settings.set(Pref.welcomed, original[Pref.welcomed])
            }
        }
    }
}
