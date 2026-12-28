package com.suna.player

import android.Manifest
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
            screen.onNodeWithContentDescription("Fullscreen").performClick()
            waitFor(hasContentDescription("Listen only"))
            screen.onNodeWithContentDescription("Listen only").performClick()
            waitFor(hasContentDescription("Minimize player"))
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
            screen.onNodeWithContentDescription("Back").assertHasClickAction()
            screen.activityRule.scenario.recreate()
            waitFor(hasText("Mountain mix"))
        } finally {
            screen.runOnUiThread { app.engine.value?.player?.pause() }
            resolver.delete(uri, null, null)
        }
    }

    private suspend fun kotlinx.coroutines.flow.Flow<List<Media>>.firstWithNavigationTitle() =
        kotlinx.coroutines.withTimeout(10_000) {
            first { list -> list.any { it.file.startsWith("Suna-Navigation-") } }
                .first { it.file.startsWith("Suna-Navigation-") }.title
        }
}
