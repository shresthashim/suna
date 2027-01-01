package com.suna.player.launcher

import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.os.PowerManager
import android.widget.RemoteViews
import com.suna.player.R
import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.design.Art
import com.suna.player.design.Artwork
import com.suna.player.domain.Lyric
import com.suna.player.domain.activeLyric
import com.suna.player.domain.parseLyrics
import com.suna.player.playback.Engine
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private typealias Pins = Map<WidgetStyle, IntArray>

internal fun List<Lyric>.widgetLine(position: Long): String? =
    getOrNull(activeLyric(position).coerceAtLeast(0))?.text?.take(256)

class WidgetPublisher(private val app: Suna) {
    private val manager get() = AppWidgetManager.getInstance(app)
    private val placements = MutableStateFlow(0L)
    private val lock = Mutex()

    private fun pins(): Pins = WidgetStyle.entries.associateWith {
        manager.getAppWidgetIds(it.component(app))
    }.filterValues { it.isNotEmpty() }

    fun changed() = placements.update { it + 1 }

    fun watch() = app.scope.launch(Dispatchers.IO) {
        val engine = app.engine.value ?: return@launch
        engine.awaitRestored()
        placements.collectLatest {
            safely {
                val pins = pins()
                if (pins.isEmpty()) return@safely
                coroutineScope {
                    pins[WidgetStyle.QuickMix]?.let { ids ->
                        launch { safely { watchMix(ids) } }
                    }
                    val players = pins - WidgetStyle.QuickMix
                    if (players.isNotEmpty()) watchPlayer(engine, players)
                }
            }
        }
    }

    // Cold refreshes do not create a player. A saved queue can be resumed with one explicit tap.
    suspend fun update() = withContext(Dispatchers.IO) {
        if (app.engine.value != null) {
            changed()
            return@withContext
        }
        safely {
            val pins = pins()
            if (pins.isEmpty()) return@safely
            val pending = app.playbackWriter.awaitPending()
            val saved = pending?.queue?.isNotEmpty() ?: app.catalog.dao.hasQueue()
            val empty = WidgetState(null, false, saved)
            lock.withLock {
                if (app.engine.value == null) publish(pins - WidgetStyle.QuickMix, empty, Art(null))
            }
            pins[WidgetStyle.QuickMix]?.let { ids ->
                val options = app.settings.read()
                val mix = app.catalog.quickMix(options[Pref.quickMix], app.catalog.snapshot(options))
                if (app.engine.value == null) publishMix(ids, mix)
            }
        }
    }

    private suspend fun watchMix(ids: IntArray) {
        val catalog = app.catalog
        val source = app.settings.values.filterNotNull().map { it[Pref.quickMix] }.distinctUntilChanged()
        source.collectLatest { chosen ->
            // No ongoing reads of the collection unless Quick mix is actually pinned.
            val changes = if (chosen == DAILY || chosen == FAVORITES || chosen == FORGOTTEN) flowOf(Unit)
                else catalog.db.invalidationTracker.createFlow("Mix", "Entry").map { Unit }
            combine(catalog.library, changes) { library, _ -> library }
                .map { library ->
                    val available = if (library.ready) library else catalog.snapshot()
                    catalog.quickMix(chosen, available)
                }
                .distinctUntilChangedBy { listOf(it.title, it.cover, it.tracks.firstOrNull()?.media) }
                .collectLatest { publishMix(ids, it) }
        }
    }

    private suspend fun publishMix(ids: IntArray, mix: QuickMix) {
        val first = mix.tracks.firstOrNull()
        val art = Artwork.get(app, first, mix.cover.takeIf { first != null }, 256)
        val state = WidgetState(null, false, false, mixTitle = mix.title, mixAvailable = first != null)
        lock.withLock { publish(mapOf(WidgetStyle.QuickMix to ids), state, art) }
    }

    private suspend fun watchPlayer(engine: Engine, pins: Pins) {
        val lyrics = pins[WidgetStyle.Lyrics]
        engine.transport.map { it.current to it.showPause }.distinctUntilChanged().collectLatest { (track, playing) ->
            val dao = app.catalog.dao
            val marks = if (track == null) flowOf(null) else dao.observeMark(track.uri)
            val words = if (lyrics == null || track == null) flowOf(null)
                else combine(dao.observeLyrics(track.uri), engine.tags, app.catalog.onlineLyrics) { local, tags, remote ->
                    local?.lyrics ?: tags.lyrics ?: remote?.takeIf { it.uri == track.uri }?.text
                }
            val art = if (pins.keys.any { it != WidgetStyle.Lyrics && it != WidgetStyle.Amoled })
                Artwork.get(app, track, null, 256) else Art(null)
            combine(marks, words) { mark, text -> mark to text }.distinctUntilChanged().collectLatest { (mark, text) ->
                val item = if (mark != null) track?.copy(mark = mark) else track
                val lines = if (text.isNullOrBlank()) emptyList() else parseLyrics(text)
                val line = lines.widgetLine(engine.clock.value.position)
                val state = WidgetState(item, playing, item != null, line)
                lock.withLock { publish(pins, state, art) }
                if (lyrics != null && lines.firstOrNull()?.atMs != null)
                    followLyrics(engine, lyrics, lines, line)
            }
        }
    }

    // Use the player's existing clock. Only send a text delta when a different line is visible.
    private suspend fun followLyrics(engine: Engine, ids: IntArray, lines: List<Lyric>, initial: String?) {
        val power = app.getSystemService(PowerManager::class.java)
        val lockScreen = app.getSystemService(KeyguardManager::class.java)
        var last = initial
        engine.clock.collect { clock ->
            val line = lines.widgetLine(clock.position) ?: return@collect
            if (line == last || app.settings.values.value?.let { engine.transport.value.savingPower(it) } != false ||
                !power.isInteractive || lockScreen.isKeyguardLocked) return@collect
            val delta = RemoteViews(app.packageName, R.layout.widget_lyrics)
            delta.setTextViewText(R.id.widget_line, line)
            manager.partiallyUpdateAppWidget(ids, delta)
            last = line
        }
    }

    private fun publish(pins: Pins, state: WidgetState, art: Art) {
        for ((style, ids) in pins) {
            val copy = art.forWidget(style)
            for (id in ids) {
                try {
                    val size = manager.getAppWidgetOptions(id)
                    val narrow = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, if (style.square) 132 else 300)
                    val wide = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, narrow)
                    val short = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, if (style.strip) 56 else 120)
                    val tall = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, short)
                    val portrait = app.widgetViews(state, copy, narrow, tall, style)
                    // Partial text updates target a single lyric layout in either orientation.
                    val views = if (wide == narrow && short == tall || style.square || style == WidgetStyle.Lyrics) portrait
                        else RemoteViews(app.widgetViews(state, copy, wide, short, style), portrait)
                    manager.updateAppWidget(id, views)
                } catch (error: RuntimeException) {
                    // A launcher may remove one instance while the others are being drawn.
                    report(error)
                }
            }
        }
    }

    private suspend fun safely(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            report(error)
        }
    }

    private fun report(error: Exception) {
        android.util.Log.w("Suna", "Widget refresh failed (" + error.javaClass.simpleName + ")")
    }
}
