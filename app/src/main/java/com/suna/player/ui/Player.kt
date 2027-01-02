package com.suna.player.ui

import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.domain.Lyric
import com.suna.player.domain.formatTime
import com.suna.player.playback.Engine
import kotlin.math.abs

@Composable
private fun Modifier.transportSwipes(model: Model, expand: Boolean, move: Boolean = true): Modifier {
    if (!model.options[Pref.gestures]) return this
    val haptic = LocalHapticFeedback.current
    val feedback by rememberUpdatedState(LocalHaptics.current)
    val animate = move && LocalMotion.current && !model.state.savingPower(model.options)
    var drag by remember(model.current?.uri) { mutableStateOf(Offset.Zero) }
    val shift by animateOffsetAsState(if (animate) drag else Offset.Zero, spring(stiffness = 700f),
        label = "sleeve drag")
    return pointerInput(model.engine, model.current?.uri, expand) {
        detectDragGestures(onDragStart = { drag = Offset.Zero }, onDragCancel = { drag = Offset.Zero },
            onDragEnd = {
                val minimum = 44.dp.toPx()
                val distance = drag
                drag = Offset.Zero
                when {
                    abs(distance.x) > minimum && abs(distance.x) > abs(distance.y) ->
                        if (distance.x > 0) model.engine?.previousTrack() else model.engine?.next()
                    expand && distance.y < -minimum -> model.go(Page.Player)
                    !expand && distance.y > minimum -> model.back()
                    else -> return@detectDragGestures
                }
                if (feedback) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            }) { event, delta -> drag += delta; event.consume() }
    }.then(if (!animate) Modifier else Modifier.graphicsLayer {
        val limit = if (expand) 28.dp.toPx() else 48.dp.toPx()
        translationX = (shift.x * .28f).coerceIn(-limit, limit)
        translationY = (shift.y * .2f).coerceIn(if (expand) -limit else 0f, if (expand) 0f else limit)
    })
}

@Composable
private fun artAccent(tint: Color?): Color {
    val palette = colors
    val dark = LocalDark.current
    return remember(palette, tint, dark) {
        if (tint == null) palette.primary
        // This color is also text on raised lyric and control surfaces.
        else MediaColors.playerAccent(tint, palette.surfaceContainerHigh, palette.onPrimary, dark)
    }
}

@Composable
fun MiniPlayer() {
    val model = ui
    val engine = model.engine ?: return
    val item = model.current ?: return
    val art = rememberArt(item, 192)
    val tint = if (model.options[Pref.tint]) art.tint else null
    val accent = artAccent(tint)
    val background by animateColorAsState(MediaColors.miniBackground(colors.surfaceContainer, tint ?: colors.surfaceContainer),
        tween(if (LocalMotion.current) 360 else 0), label = "cover tint")
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp), color = background, contentColor = colors.onSurface,
        shadowElevation = Dimensions.miniElevation) {
        Column(Modifier.transportSwipes(model, true).clickable(role = Role.Button, onClickLabel = "Open player") {
            model.go(Page.Player)
        }) {
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Crossfade(item, Modifier.weight(1f), tween(if (LocalMotion.current) 170 else 0),
                    label = "mini player song") { song ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Cover(song, Modifier.size(44.dp), 8.dp, art = if (song.uri == item.uri) art else null)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Line(song.title, style = type.titleSmall)
                            Line(song.credit, style = type.bodySmall, color = MediaColors.miniLabel(colors.onSurface))
                        }
                    }
                }
                Action(if (model.state.showPause) R.drawable.ic_pause else R.drawable.ic_play,
                    if (model.state.showPause) "Pause" else "Play", click = engine::toggle)
                Action(R.drawable.ic_next, "Next", click = engine::next)
            }
            val progress by engine.clock.collectAsStateWithLifecycle()
            LinearProgressIndicator(progress = { if (progress.duration == 0L) 0f else
                (progress.position.toFloat() / progress.duration).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp), color = accent,
                trackColor = colors.onSurface.copy(alpha = .12f), drawStopIndicator = {})
        }
    }
}

@Composable
fun NowPlaying() {
    val model = ui
    val item = model.current ?: return
    val engine = model.engine ?: return
    val lines = songWords(item, engine).lines
    val art = rememberArt(item, 1024)
    val tint = art.tint.takeIf { model.options[Pref.tint] }
    val accent = artAccent(tint)
    val glow = tint?.takeUnless { model.options[Pref.theme] == "AMOLED" } ?: colors.background
    val top by animateColorAsState(MediaColors.playerTop(colors.background, glow, LocalDark.current),
        tween(if (LocalMotion.current && !model.state.savingPower(model.options)) 360 else 0), label = "album lighting")
    MaterialTheme(colorScheme = colors.copy(primary = accent, onPrimaryContainer = accent,
        primaryContainer = accent.copy(alpha = .14f))) {
        PlayerLayout(model, item, art, engine, lines, top)
    }
}

@Composable
private fun PlayerLayout(model: Model, item: Item, art: Art, engine: Engine, lines: List<Lyric>, top: Color) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(
        0f to top, .76f to colors.background)).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val side = maxWidth >= 680.dp || (maxWidth > maxHeight && maxHeight < 520.dp)
        val width = maxWidth
        val height = maxHeight
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Action(R.drawable.ic_down, "Minimize player", click = model::back)
                Spacer(Modifier.weight(1f))
                if (item.video) {
                    val compact = width < 360.dp || largeText && width < 460.dp
                    Pill("Listen", model.state.listen, R.drawable.ic_headphones.takeUnless { compact }, compact) { engine.listen(true) }
                    Spacer(Modifier.width(4.dp))
                    Pill("Watch", !model.state.listen, R.drawable.ic_video.takeUnless { compact }, compact) { engine.listen(false) }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(5f)) {
                        Line("Now playing", style = type.labelMedium)
                        Line(item.album, style = type.bodySmall, color = MediaColors.albumLabel(colors.onSurface))
                    }
                }
                Spacer(Modifier.weight(1f))
                Action(R.drawable.ic_more, "Track options") { model.track(item) }
            }
            if (side) {
                Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    ArtStage(item, art, Modifier.weight(1f).heightIn(max = (height - 76.dp).coerceAtLeast(128.dp)))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { ControlDeck(item, engine, lines) }
                }
            } else {
                // Measure the controls first. Long titles, the meter and a timed lyric preview all
                // change the space left for art. Keep a minimum cover and allow large text to scroll.
                val watch = item.video && !model.state.listen
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
                    val viewport = constraints.maxHeight
                    Layout(content = {
                        ArtStage(item, art, Modifier)
                        ControlDeck(item, engine, lines)
                    }, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { children, bounds ->
                        val deck = children[1].measure(bounds.copy(minHeight = 0))
                        val top = 12.dp.roundToPx()
                        val gap = 16.dp.roundToPx()
                        val max = minOf(bounds.maxWidth, 520.dp.roundToPx())
                        val min = if (watch) max * 9 / 16 else minOf(max, 176.dp.roundToPx())
                        val size = (viewport - deck.height - top - gap).coerceIn(min, max)
                        val stage = children[0].measure(Constraints.fixed(if (watch) max else size, size))
                        val controlsY = top + stage.height + gap
                        layout(bounds.maxWidth, maxOf(viewport, controlsY + deck.height)) {
                            stage.placeRelative((bounds.maxWidth - stage.width) / 2, top)
                            deck.placeRelative(0, controlsY)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtStage(item: Item, art: Art, modifier: Modifier) {
    val model = ui
    Box(modifier.transportSwipes(model, false, move = !item.video || model.state.listen)
        .semantics {
            if (!item.video || model.state.listen) contentDescription = "Album artwork"
        }, contentAlignment = Alignment.Center) {
        if (item.video && !model.state.listen) {
            Box(Modifier.fillMaxWidth().aspectRatio(16/9f).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
                VideoSurface(Modifier.fillMaxSize(), 0, Page.Player, thumbnail = art)
                Box(Modifier.fillMaxSize().clickable(onClickLabel = "Fullscreen video") { model.go(Page.Video) })
                Action(R.drawable.ic_expand, "Fullscreen", Modifier.align(Alignment.BottomEnd)
                    .background(Ink.copy(alpha = .6f), CircleShape), tint = Paper) { model.go(Page.Video) }
            }
        } else {
            Crossfade(item.uri, animationSpec = tween(if (LocalMotion.current) 260 else 0), label = "sleeve") { id ->
                val cover = if (id == item.uri) item else model.library.byId[id]
                Cover(cover, Modifier.aspectRatio(1f).fillMaxWidth(), 20.dp, 1024,
                    art = if (id == item.uri) art else null)
            }
        }
    }
}

@Composable
private fun ControlDeck(item: Item, engine: Engine, lines: List<Lyric>) {
    val model = ui
    val state = model.state
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Line(item.title, style = type.headlineMedium, max = 2)
                Line(if (state.waitingForFocus) "Paused during interruption" else item.credit,
                    style = type.bodyLarge, color = colors.onSurfaceVariant)
            }
            Action(if (item.mark.favorite) R.drawable.ic_liked else R.drawable.ic_heart,
                if (item.mark.favorite) "Remove favorite" else "Favorite", active = item.mark.favorite,
                size = 28.dp) { model.favorite(item) }
        }
        state.error?.let { error ->
            Text(error, color = colors.error, style = type.bodyMedium)
            if (item.online && item.provider == Provider.YouTube) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ model.openSong(context, item) }) { Text("Open YouTube Music") }
                    TextButton({ model.tryAudius(item) }) { Text("Try Audius") }
                }
            }
        }
        if (model.showMeter) Meter()
        SeekBar(engine)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Action(R.drawable.ic_shuffle, "Shuffle", active = state.shuffle, click = engine::shuffle)
            Action(R.drawable.ic_previous, "Previous", size = 32.dp, click = engine::previous)
            PlayButton(state.showPause, 72.dp, state.loading, click = engine::toggle)
            Action(R.drawable.ic_next, "Next", size = 32.dp, click = engine::next)
            Action(if (state.repeat == 1) R.drawable.ic_one else R.drawable.ic_repeat,
                when (state.repeat) { 1 -> "Repeat one"; 2 -> "Repeat all"; else -> "Repeat off" },
                active = state.repeat != 0, click = engine::repeat)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Action(R.drawable.ic_lyrics, "Lyrics") { model.go(Page.Lyrics) }
            Action(R.drawable.ic_eq, "Equalizer") { model.go(Page.Sound) }
            Action(R.drawable.ic_moon, "Sleep timer", active = state.sleepUntil != null || state.endOfTrack) {
                model.panel = Panel.Timer
            }
            Action(R.drawable.ic_settings, "Advanced controls", active = state.loopA != null) {
                model.panel = Panel.Advanced
            }
            Action(R.drawable.ic_queue, "Queue") { model.go(Page.Queue) }
        }
        LyricPreview(lines, engine)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ output(context) }, Modifier.weight(1f)) {
                Glyph(R.drawable.ic_headphones, size = 18.dp, tint = colors.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Line(state.route.label, style = type.labelMedium, color = colors.onSurfaceVariant)
            }
            TextButton({ model.panel = Panel.Speed }) {
                Text(speedLabel(model.options[Pref.speed]), style = type.labelMedium)
            }
        }
    }
}

internal fun speedLabel(percent: Int) = (percent / 100f).toString().removeSuffix(".0") + "×"

fun output(context: Context) {
    val shown = Build.VERSION.SDK_INT >= 34 && runCatching {
        MediaRouter2.getInstance(context).showSystemOutputSwitcher()
    }.getOrDefault(false)
    if (!shown) {
        val action = if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
        context.startActivity(Intent(action))
    }
}

@Composable
fun SeekBar(engine: Engine, video: Boolean = false) {
    if (!video) {
        WaveSeekBar(engine, ui.current?.uri ?: return)
        return
    }
    val clock by engine.clock.collectAsStateWithLifecycle()
    var thumb by remember { mutableStateOf<Float?>(null) }
    val duration = clock.duration.coerceAtLeast(0)
    val progress = thumb ?: if (duration == 0L) 0f else (clock.position.toFloat() / duration).coerceIn(0f, 1f)
    val tint = Paper
    val inactive = Paper.copy(alpha = .22f)
    val slider = remember { SliderState(progress) }
    val preview = thumb?.let { (duration * it).toLong() } ?: clock.position
    LaunchedEffect(progress) { slider.value = progress }
    Slider(state = slider, onValueChange = { thumb = it },
        modifier = Modifier.fillMaxWidth().semantics {
            contentDescription = "Playback position"
            stateDescription = listeningTime(preview / 1000) + " of " + listeningTime(duration / 1000)
        }, enabled = duration > 0,
        onValueChangeFinished = { thumb?.let { engine.seek((it * duration).toLong()) }; thumb = null },
        thumb = { Box(Modifier.size(if (thumb != null) 20.dp else 14.dp).background(tint, CircleShape)) },
        track = {
            Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                val y = size.height / 2
                drawLine(inactive, Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                drawLine(tint, Offset(0f, y), Offset(progress * size.width, y), size.height, StrokeCap.Round)
            }
        })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val color = Paper
        val style = type.bodySmall.copy(fontFeatureSettings = "tnum")
        Text(formatTime(preview), style = style, color = color)
        Text(formatTime(duration), style = style, color = color)
    }
}
