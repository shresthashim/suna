package com.suna.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.Options
import com.suna.player.design.Line
import com.suna.player.design.SunaTheme
import com.suna.player.design.colors
import com.suna.player.design.type
import com.suna.player.ui.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TileTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()

    @Test fun artistTextMatchesAnUnclippedLineBelowEveryCoverShape() {
        data class Sample(val name: String, val wide: Boolean = false, val round: Boolean = false, val scale: Float = 1f)
        val samples = listOf(Sample("Asha"), Sample("Jaya", wide = true), Sample("ज्योति", round = true),
            Sample("Asha", scale = 2f))
        val current = mutableStateOf(samples.first())
        var taps = 0
        var holds = 0
        screen.setContent {
            val sample = current.value
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, sample.scale)) {
                SunaTheme(Options()) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.systemBarsPadding().padding(16.dp)) {
                            val width = if (sample.wide) 204.dp else 146.dp
                            Tile(null, Modifier.width(width).testTag("tile"), "Amber Light", sample.name,
                                wide = sample.wide, artist = sample.round, onLong = { holds++ }) { taps++ }
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.width(width)) {
                                Line(sample.name, Modifier.testTag("reference"), type.bodySmall, colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        for (sample in samples) {
            screen.runOnIdle { current.value = sample }
            // A rounded parent can erase pixels even though the text bounds and semantics
            // are identical. Compare with the same font on this device, outside the card.
            val artist = screen.onNode(hasText(sample.name) and hasAnyAncestor(hasTestTag("tile")), useUnmergedTree = true)
            val actual = artist.captureToImage().toPixelMap()
            val reference = screen.onNodeWithTag("reference").captureToImage().toPixelMap()
            assertEquals(reference.width, actual.width)
            assertEquals(reference.height, actual.height)
            var ink = 0
            var lost = 0
            for (y in 0 until reference.height) for (x in 0 until reference.width) {
                if (reference[x, y].red > .5f) ink++
                if (reference[x, y].red - actual[x, y].red > .1f) lost++
            }
            assertTrue("Missing control text for $sample", ink > 0)
            assertEquals("Clipped artist pixels for $sample", 0, lost)
            if (sample === samples.first()) screen.onNodeWithTag("tile").captureFixture("song-card")
        }
        val tile = screen.onNodeWithTag("tile")
        tile.performTouchInput { click() }
        tile.performTouchInput { longClick() }
        screen.runOnIdle {
            assertEquals(1, taps)
            assertEquals(1, holds)
        }
    }
}
