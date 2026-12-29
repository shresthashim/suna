package com.suna.player

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.ShortcutManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.widget.ImageView
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.Item
import com.suna.player.data.Media
import com.suna.player.data.Mark
import com.suna.player.design.Art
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

    @Test fun sixPrivateWidgetsInflateAtSmallAndLargeTextSizes() {
        val manager = AppWidgetManager.getInstance(app)
        val expected = setOf("Minimal", "Artwork", "Vinyl", "Lyrics", "Quick mix", "AMOLED")
        val styles = WidgetStyle.entries
        assertEquals(expected, styles.map { it.title }.toSet())
        val installed = manager.installedProviders.filter { it.provider.packageName == app.packageName }
        assertEquals(expected.size, installed.size)
        for (style in styles) {
            val provider = installed.single { it.provider == style.component(app) }
            assertEquals(0, provider.updatePeriodMillis)
            assertEquals(style.layout, provider.initialLayout)
            assertFalse(app.packageManager.getReceiverInfo(provider.provider, 0).exported)
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (scale in listOf(1f, 2f)) {
                val configuration = Configuration(app.resources.configuration).also { it.fontScale = scale }
                val context = app.createConfigurationContext(configuration)
                val host = FrameLayout(context)
                val item = Item(Media("content://local/one", "test", "One.mp3", "Music", false))
                val state = WidgetState(item, true, true, "साँझ", "Drive home", true)
                for (style in styles) {
                    val width = if (style.square) 112 else if (style.strip) 264 else 252
                    val height = if (style.strip) 56 else 110
                    val views = context.widgetViews(state, null, width, height, style)
                    val view = views.apply(context, host)
                    fun measure(dp: Int) = View.MeasureSpec.makeMeasureSpec(
                        (dp * context.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY)
                    view.measure(measure(width), measure(height))
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                    assertTrue(style.title, view.hasOnClickListeners())
                    when (style) {
                        WidgetStyle.Lyrics -> assertEquals("साँझ", view.findViewById<TextView>(R.id.widget_line).text)
                        WidgetStyle.QuickMix -> assertEquals("Play Drive home", view.contentDescription)
                        else -> {
                            val toggle = view.findViewById<View>(R.id.widget_toggle)
                            assertEquals("Pause", toggle.contentDescription)
                            assertTrue(toggle.hasOnClickListeners())
                            assertTrue(style.title, toggle.measuredHeight >= 47 * context.resources.displayMetrics.density)
                        }
                    }
                    val empty = context.widgetViews(WidgetState(null, false, false), null, width, height, style)
                    empty.reapply(context, view)
                    when (style) {
                        WidgetStyle.Lyrics -> assertEquals("Choose a song in Suna", view.findViewById<TextView>(R.id.widget_line).text)
                        WidgetStyle.QuickMix -> assertEquals("Choose a mix", view.contentDescription)
                        else -> assertEquals("Open Suna", view.findViewById<View>(R.id.widget_toggle).contentDescription)
                    }
                }
            }
        }
    }

    @Test fun artworkAndVinylReplaceTheCoverAndFavoriteOnTrackChange() {
        val bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val photo = Art(bitmap, androidx.compose.ui.graphics.Color.Blue)
        val media = Media("content://local/one", "test", "One.mp3", "Music", false)
        val first = WidgetState(Item(media, Mark(media.uri, favorite = true)), false, true)
        val second = WidgetState(Item(media.copy(uri = "content://local/two")), true, true)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val host = FrameLayout(app)
            for (style in listOf(WidgetStyle.Artwork, WidgetStyle.Vinyl)) {
                val art = photo.forWidget(style)
                val cover = checkNotNull(art.cover)
                assertTrue(cover.width <= 288)
                assertEquals(0, Color.alpha(cover.getPixel(0, 0)))
                assertEquals(Color.BLUE, cover.getPixel(cover.width / 2, cover.height / 2 + 32))
                val view = app.widgetViews(first, art, 308, 134, style).apply(app, host)
                val image = view.findViewById<ImageView>(R.id.widget_cover)
                assertNotNull(image.drawable)
                val heart = view.findViewById<View>(R.id.widget_favorite)
                if (style == WidgetStyle.Artwork) {
                    assertTrue(heart.hasOnClickListeners())
                    assertEquals("Remove from favorites", heart.contentDescription)
                }
                app.widgetViews(second, null, 308, 134, style).reapply(app, view)
                assertNotNull(image.drawable)
                assertEquals("Pause", view.findViewById<View>(R.id.widget_toggle).contentDescription)
                if (style == WidgetStyle.Artwork) assertEquals("Add to favorites", heart.contentDescription)
            }
        }
    }
}
