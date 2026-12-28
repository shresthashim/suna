package com.suna.player.launcher

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.graphics.createBitmap
import com.suna.player.R
import com.suna.player.Suna
import com.suna.player.data.Item
import com.suna.player.design.Artwork
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

internal enum class WidgetCommand { PREVIOUS, TOGGLE, NEXT }
internal data class WidgetState(val item: Item?, val playing: Boolean, val hasQueue: Boolean)

internal fun Context.widgetIntent(command: WidgetCommand) = PendingIntent.getBroadcast(
    this, command.ordinal,
    Intent(this, PlayerWidget::class.java).setAction("$packageName.widget." + command.name)
        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

internal fun Context.widgetViews(state: WidgetState, art: Bitmap?, width: Int, height: Int = 56): RemoteViews {
    val tall = width >= 276 && height >= 108 && resources.configuration.fontScale <= 1.25f
    return RemoteViews(packageName, if (tall) R.layout.player_widget_tall else R.layout.player_widget).apply {
        val open = PendingIntent.getActivity(this@widgetViews, 12, launchIntent("OPEN"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        setOnClickPendingIntent(R.id.widget, open)
        setTextViewText(R.id.widget_title, state.item?.title ?: getString(R.string.wordmark))
        setTextViewText(R.id.widget_credit, state.item?.credit ?:
            getString(if (state.hasQueue) R.string.widget_resume else R.string.tagline))
        if (art != null) setImageViewBitmap(R.id.widget_cover, art)
        else setImageViewResource(R.id.widget_cover, R.drawable.suna)
        setViewVisibility(R.id.widget_cover, if (width >= 252 || width < 160) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_text, if (width >= 160) View.VISIBLE else View.INVISIBLE)
        setViewVisibility(R.id.widget_previous, if (state.hasQueue && (tall || width >= 300)) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_next, if (state.hasQueue && width >= 216) View.VISIBLE else View.GONE)
        setImageViewResource(R.id.widget_toggle, if (state.playing) R.drawable.ic_pause else R.drawable.ic_play)
        setContentDescription(R.id.widget_toggle, getString(when {
            !state.hasQueue -> R.string.widget_open
            state.playing -> R.string.widget_pause
            else -> R.string.widget_play
        }))
        setOnClickPendingIntent(R.id.widget_toggle, if (state.hasQueue) widgetIntent(WidgetCommand.TOGGLE) else open)
        setOnClickPendingIntent(R.id.widget_previous, widgetIntent(WidgetCommand.PREVIOUS))
        setOnClickPendingIntent(R.id.widget_next, widgetIntent(WidgetCommand.NEXT))
    }
}

// The launcher receives a small copy, never a media URI or a full-size bitmap.
private fun Bitmap.widgetCopy(): Bitmap {
    val dest = createBitmap(144, 144)
    val canvas = Canvas(dest)
    val rect = RectF(0f, 0f, 144f, 144f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawRoundRect(rect, 32f, 32f, paint)
    paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
    val x = (width - height).coerceAtLeast(0) / 2
    val y = (height - width).coerceAtLeast(0) / 2
    canvas.drawBitmap(this, Rect(x, y, width - x, height - y), rect, paint)
    return dest
}

class WidgetPublisher(private val app: Suna) {
    private val lock = Mutex()

    fun watch() = app.scope.launch {
        val engine = app.engine.value ?: return@launch
        engine.awaitRestored()
        engine.transport.map { it.current to (it.playing || it.loading) }
            .distinctUntilChanged().collectLatest { update() }
    }

    suspend fun update() {
        try {
            withContext(Dispatchers.IO) {
                lock.withLock {
                    val manager = AppWidgetManager.getInstance(app) ?: return@withLock
                    val ids = manager.getAppWidgetIds(ComponentName(app, PlayerWidget::class.java))
                    if (ids.isEmpty()) return@withLock
                    val transport = app.engine.value?.transport?.value
                    val current = transport?.current
                    val state = WidgetState(current, transport?.playing == true || transport?.loading == true,
                        current != null || (transport == null && app.catalog.dao.hasQueue()))
                    val art = Artwork.get(app, current, null, 192).bitmap
                        ?.takeUnless { it.config == Bitmap.Config.HARDWARE }?.widgetCopy()
                    for (id in ids) {
                        val size = manager.getAppWidgetOptions(id)
                        val narrow = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
                        val wide = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, narrow)
                        val short = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56)
                        val tall = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, short)
                        val variants = RemoteViews(app.widgetViews(state, art, wide, short),
                            app.widgetViews(state, art, narrow, tall))
                        manager.updateAppWidget(id, variants)
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.w("Suna", "Widget refresh failed (" + error.javaClass.simpleName + ")")
        }
    }
}

class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = runRequest(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        runRequest(context)

    override fun onReceive(context: Context, intent: Intent) {
        val command = WidgetCommand.entries.firstOrNull {
            intent.action == context.packageName + ".widget." + it.name
        }
        if (command == null) super.onReceive(context, intent) else runRequest(context, command)
    }

    private fun runRequest(context: Context, command: WidgetCommand? = null) {
        val app = context.applicationContext as Suna
        val pending = goAsync()
        app.scope.launch {
            try {
                if (command != null) {
                    val ok = withTimeoutOrNull(6_000) { control(app, command) }
                    if (ok != true) Toast.makeText(app, "Open Suna to choose a track", Toast.LENGTH_SHORT).show()
                }
                withTimeoutOrNull(1800) { app.widgets.update() }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Toast.makeText(app, "Open Suna to resume playback", Toast.LENGTH_SHORT).show()
            } finally {
                pending.finish()
            }
        }
    }

    // Only a user gesture connects to playback. Placement, resize and launcher refresh never start audio.
    private suspend fun control(app: Suna, command: WidgetCommand): Boolean {
        SessionLink(app).use { link ->
            withContext(Dispatchers.IO) { link.future.get(4, TimeUnit.SECONDS) }
            val engine = app.engine.filterNotNull().first()
            engine.awaitRestored()
            if (engine.transport.value.current == null) return false
            when (command) {
                WidgetCommand.TOGGLE -> engine.toggle()
                WidgetCommand.PREVIOUS -> engine.previous()
                WidgetCommand.NEXT -> engine.next()
            }
            if (engine.player.playWhenReady) engine.transport.first { it.playing || it.error != null }
            return engine.transport.value.error == null
        }
    }
}
