package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.design.*
import com.suna.player.domain.formatTime
import com.suna.player.playback.Engine
import com.suna.player.playback.Waveform
import kotlin.math.sqrt

internal fun scrubPosition(from: Float, delta: Float, width: Float, fine: Boolean): Float =
    (from + delta / width.coerceAtLeast(1f) * if (fine) .1f else 1f).coerceIn(0f, 1f)

@Composable
internal fun WaveSeekBar(engine: Engine, id: String) {
    val clock by engine.clock.collectAsStateWithLifecycle()
    val duration = clock.duration.coerceAtLeast(0)
    var thumb by remember(id, duration) { mutableStateOf<Float?>(null) }
    var fine by remember(id, duration) { mutableStateOf(false) }
    val progress = thumb ?: if (duration == 0L) 0f else (clock.position.toFloat() / duration).coerceIn(0f, 1f)
    val preview = thumb?.let { (duration * it).toLong() } ?: clock.position
    val tint = colors.primary
    val muted = colors.onSurface.copy(alpha = .32f)
    DisposableEffect(engine) {
        val owner = Any()
        engine.waveformVisible(owner, true)
        onDispose { engine.waveformVisible(owner, false) }
    }

    fun seekTo(value: Float) {
        engine.seek((duration * value.coerceIn(0f, 1f)).toLong())
    }
    fun nudge(by: Long): Boolean {
        if (duration <= 0L) return false
        engine.seek((clock.position + by).coerceIn(0, duration))
        return true
    }
    val input = if (duration == 0L) Modifier else Modifier
        .pointerInput(engine, id, duration) {
            detectTapGestures { seekTo(it.x / size.width.coerceAtLeast(1)) }
        }
        .pointerInput(engine, id, duration) {
            // Own only horizontal drags so a vertically scrolling player keeps working.
            detectHorizontalDragGestures(
                onDragStart = { thumb = (it.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) },
                onDragEnd = { thumb?.let(::seekTo); thumb = null; fine = false },
                onDragCancel = { thumb = null; fine = false },
            ) { change, delta ->
                change.consume()
                fine = change.position.y < -32.dp.toPx()
                thumb = scrubPosition(thumb ?: 0f, delta, size.width.toFloat(), fine)
            }
        }
        .onKeyEvent { event ->
            event.type == KeyEventType.KeyDown && when (event.key) {
                Key.DirectionLeft -> nudge(-1000)
                Key.DirectionRight -> nudge(1000)
                else -> false
            }
        }.focusable()
    Canvas(Modifier.fillMaxWidth().height(48.dp).semantics {
        contentDescription = "Playback position"
        stateDescription = listeningTime(preview / 1000) + " of " + listeningTime(duration / 1000)
        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
        if (duration > 0) {
            setProgress { seekTo(it); true }
            customActions = listOf(CustomAccessibilityAction("Back one second") { nudge(-1000) },
                CustomAccessibilityAction("Forward one second") { nudge(1000) })
        } else disabled()
    }.then(input)) {
        val peaks = engine.pipeline.waveform.peaks(id)
        val width = size.width / Waveform.BARS
        val stroke = (width * .6f).coerceAtMost(3.dp.toPx())
        val y = center.y
        val cursor = progress * size.width
        repeat(Waveform.BARS) { index ->
            val x = (index + .5f) * width
            val level = (peaks?.get(index) ?: 0) / 32768f
            val extent = 1.dp.toPx() + sqrt(level) * 13.dp.toPx()
            drawLine(if (x <= cursor) tint else muted, Offset(x, y - extent), Offset(x, y + extent),
                stroke, StrokeCap.Round)
        }
        val half = if (thumb == null) 16.dp.toPx() else 20.dp.toPx()
        drawLine(tint, Offset(cursor, y - half), Offset(cursor, y + half), 4.dp.toPx(), StrokeCap.Round)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val text = type.bodySmall.copy(fontFeatureSettings = "tnum")
        Text(formatTime(preview), style = text, color = if (thumb != null) tint else colors.onSurfaceVariant)
        if (thumb != null) Text(if (fine) "Fine seek" else "Slide up for precision",
            style = text, color = tint, maxLines = 1)
        Text(formatTime(duration), style = text, color = colors.onSurfaceVariant)
    }
}
