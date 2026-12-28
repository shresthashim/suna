package com.suna.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.suna.player.data.*
import com.suna.player.design.SunaTheme
import com.suna.player.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QueueControlsTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()

    @Test fun tapMenuAndAccessibilityMovesPreserveTheSelectedRecording() {
        val entries = (1..7).map { Item(Media("content://test/$it", "test", "Track $it.wav", "Music", false)) }
        var queue by mutableStateOf(entries)
        val selected = entries.first()
        screen.setContent {
            val model = remember { ViewModelProvider(screen.activity)[Model::class.java] }
            CompositionLocalProvider(LocalModel provides model) {
                SunaTheme(Options()) {
                    QueueList(queue, queue.indexOf(selected), rememberLazyListState(), Modifier.fillMaxSize(),
                        jump = { fail("Reordering must not start playback") },
                        move = { from, to -> queue = queue.toMutableList().apply { add(to, removeAt(from)) } },
                        remove = { fail("No item should be removed") })
                }
            }
        }
        val handle = screen.onNodeWithContentDescription("Reorder Track 1")
        handle.assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        handle.performClick()
        screen.onNodeWithText("Move down").performClick()
        screen.runOnIdle { assertEquals(1, queue.indexOf(selected)) }
        val actions = handle.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        screen.runOnIdle {
            assertTrue(actions.single { it.label == "Move up" }.action())
        }
        screen.runOnIdle { assertEquals(entries, queue) }
        screen.onNodeWithContentDescription("Reorder Track 3").performClick()
        screen.onNodeWithText("Play next").performClick()
        screen.runOnIdle {
            assertEquals(selected, queue.first())
            assertEquals(entries[2], queue[1])
            assertEquals(entries.size, queue.size)
        }
    }
}
