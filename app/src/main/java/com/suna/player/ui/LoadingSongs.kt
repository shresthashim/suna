package com.suna.player.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge

/** One drawing and one accessibility node for the whole placeholder. */
@Composable
internal fun LoadingSongs(label: String, count: Int = 4) {
    val pulse = if (LocalMotion.current && !ui.state.savingPower(ui.options)) {
        rememberInfiniteTransition(label = "catalog").animateFloat(.06f, .13f,
            infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "loading")
    } else null
    val ink = colors.onSurface
    Canvas(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 8.dp)
        .height((count * 68).dp).semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }) {
        val paint = ink.copy(alpha = pulse?.value ?: .1f)
        val start = 64.dp.toPx()
        val available = (size.width - start).coerceAtLeast(0f)
        repeat(count) { index ->
            val top = (68 * index + 8).dp.toPx()
            drawRoundRect(paint, Offset(0f, top), Size(50.dp.toPx(), 50.dp.toPx()), CornerRadius(10.dp.toPx()))
            drawRoundRect(paint, Offset(start, top + 7.dp.toPx()),
                Size(available * (.74f - .08f * (index % 3)), 13.dp.toPx()), CornerRadius(6.dp.toPx()))
            drawRoundRect(paint, Offset(start, top + 30.dp.toPx()),
                Size(available * (.35f + .05f * (index % 3)), 10.dp.toPx()), CornerRadius(5.dp.toPx()))
        }
    }
}
