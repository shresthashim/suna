package com.suna.player.launcher

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.suna.player.R
import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.playback.SessionLink
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

// Keep the original component and transport actions so Android can update existing pins.
internal enum class WidgetCommand { PREVIOUS, TOGGLE, NEXT, FAVORITE, MIX }

private const val EXPECTED = "expected"

internal fun Context.widgetIntent(command: WidgetCommand, expected: String? = null) = PendingIntent.getBroadcast(
    this, expected?.hashCode() ?: command.ordinal,
    Intent(this, PlayerWidget::class.java).setAction("$packageName.widget." + command.name)
        .putExtra(EXPECTED, expected).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

class ArtworkWidget : PlayerWidget()
class VinylWidget : PlayerWidget()
class LyricsWidget : PlayerWidget()
class QuickMixWidget : PlayerWidget()
class AmoledWidget : PlayerWidget()

open class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = runRequest(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        runRequest(context)
    override fun onDeleted(context: Context, ids: IntArray) = runRequest(context)

    override fun onReceive(context: Context, intent: Intent) {
        val command = WidgetCommand.entries.firstOrNull {
            intent.action == context.packageName + ".widget." + it.name
        }
        if (command == null) super.onReceive(context, intent)
        else runRequest(context, command, intent.getStringExtra(EXPECTED))
    }

    private fun runRequest(context: Context, command: WidgetCommand? = null, expected: String? = null) {
        val app = context.applicationContext as Suna
        val pending = goAsync()
        app.scope.launch {
            try {
                if (command == null) {
                    withTimeoutOrNull(7_000) { app.widgets.update() }
                } else if (withTimeoutOrNull(7_000) { control(app, command, expected) } != true) {
                    val message = if (command == WidgetCommand.MIX) R.string.widget_mix_empty
                        else R.string.widget_resume_failed
                    Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                    app.widgets.changed()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Toast.makeText(app, R.string.widget_resume_failed, Toast.LENGTH_SHORT).show()
            } finally {
                pending.finish()
            }
        }
    }

    // Placement, resizing and passive refresh never connect to the playback service.
    private suspend fun control(app: Suna, command: WidgetCommand, expected: String?): Boolean {
        SessionLink(app).use { link ->
            withContext(Dispatchers.IO) { link.future.get(4, TimeUnit.SECONDS) }
            val engine = app.engine.filterNotNull().first()
            engine.awaitRestored()
            val current = engine.transport.value.current
            if (command != WidgetCommand.MIX && current == null) return false
            when (command) {
                WidgetCommand.TOGGLE -> engine.toggle()
                WidgetCommand.PREVIOUS -> engine.previous()
                WidgetCommand.NEXT -> engine.next()
                WidgetCommand.FAVORITE -> {
                    // A late tap on a previous cover must never favorite the next track.
                    if (current == null || current.uri != expected) return false
                    if (current.online && !app.onlineEnabled ||
                        !current.online && !app.catalog.currentGrants().allows(current.media)) return false
                    app.catalog.update(current.uri) { it.copy(favorite = !it.favorite) }
                    return true
                }
                WidgetCommand.MIX -> {
                    val tracks = withContext(Dispatchers.IO) {
                        val options = app.settings.read()
                        app.catalog.quickMix(options[Pref.quickMix], app.catalog.snapshot(options)).tracks
                    }
                    if (tracks.isEmpty()) return false
                    engine.play(tracks, 0)
                    engine.awaitSelection()
                }
            }
            if (engine.player.playWhenReady) engine.transport.first { it.playing || it.error != null }
            return engine.transport.value.error == null
        }
    }
}
