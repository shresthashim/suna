package com.suna.player

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.ShortcutManager
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.Item
import com.suna.player.data.Media
import com.suna.player.launcher.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherTest {
    private val app = ApplicationProvider.getApplicationContext<Suna>()

    @Test fun shortcutsContainOnlyStableDestinations() = runBlocking {
        val manager = checkNotNull(app.getSystemService(ShortcutManager::class.java))
        app.publishShortcuts()
        val expected = listOf("SEARCH", "FAVORITES", "LIBRARY").take(manager.maxShortcutCountPerActivity)
        withTimeout(5000) {
            while (manager.dynamicShortcuts.map { it.id }.toSet() != expected.toSet()) delay(50)
        }
        for (entry in manager.dynamicShortcuts) {
            assertEquals(app.packageName + "." + entry.id, entry.intent?.action)
            assertEquals(ComponentName(app, MainActivity::class.java), entry.intent?.component)
            assertNull(entry.intent?.data)
        }
    }

    @Test fun widgetLayoutsAreResponsiveAndHaveNoPolling() {
        val manager = AppWidgetManager.getInstance(app)
        val provider = manager.installedProviders.first { it.provider == ComponentName(app, PlayerWidget::class.java) }
        assertEquals(0, provider.updatePeriodMillis)
        val clip = Item(Media("content://test/one", "test", "One.mp3", "Music", false, artist = "Two"))
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val host = FrameLayout(app)
            fun render(width: Int, state: WidgetState) = app.widgetViews(state, null, width).apply(app, host)
            val compact = render(132, WidgetState(null, false, false))
            assertEquals(View.GONE, compact.findViewById<View>(R.id.widget_next).visibility)
            assertEquals("Open Suna", compact.findViewById<View>(R.id.widget_toggle).contentDescription)
            val wide = render(336, WidgetState(clip, true, true))
            assertEquals("One", wide.findViewById<TextView>(R.id.widget_title).text.toString())
            assertEquals("Two", wide.findViewById<TextView>(R.id.widget_credit).text.toString())
            assertEquals("Pause", wide.findViewById<View>(R.id.widget_toggle).contentDescription)
            assertEquals(View.VISIBLE, wide.findViewById<View>(R.id.widget_previous).visibility)
            assertTrue(wide.findViewById<View>(R.id.widget_next).hasOnClickListeners())
            val tall = app.widgetViews(WidgetState(clip, true, true), null, 292, 126).apply(app, host)
            assertEquals("One", tall.findViewById<TextView>(R.id.widget_title).text.toString())
        }
    }
}
