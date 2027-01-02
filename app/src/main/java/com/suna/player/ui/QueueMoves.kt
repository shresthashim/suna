package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.suna.player.R
import com.suna.player.data.Item
import com.suna.player.design.*
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.roundToInt

private data class Move(val label: String, val index: Int, val icon: Int)

private fun moves(index: Int, current: Int, last: Int) = buildList {
    if (index > 0) add(Move("Move up", index - 1, R.drawable.ic_up))
    if (index < last) add(Move("Move down", index + 1, R.drawable.ic_down))
    if (current >= 0 && index != current && index != current + 1)
        add(Move("Play next", if (index < current) current else current + 1, R.drawable.ic_next))
    if (index > 1) add(Move("Move to start", 0, R.drawable.ic_previous))
    if (index < last - 1) add(Move("Move to end", last, R.drawable.ic_next))
}

private data class Drag(val index: Int, val center: Float, val height: Int)
private class HandlePress(var time: Long = -1, var index: Int = -1)
private fun LazyListState.closest(y: Float) =
    layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - y) }?.index

@Composable
internal fun QueueList(
    items: List<Item>, current: Int, state: LazyListState, modifier: Modifier,
    jump: (Int) -> Unit, move: (Int, Int) -> Unit, remove: ((Int) -> Unit)?,
    suggested: Int = -1,
) {
    var lifted by remember(items) { mutableStateOf<Drag?>(null) }
    val handle = remember { HandlePress() }
    val haptic = LocalHapticFeedback.current
    val vibrate = LocalHaptics.current
    val drop by remember(state, items) { derivedStateOf { lifted?.let { state.closest(it.center) } } }
    val density = androidx.compose.ui.platform.LocalDensity.current

    LaunchedEffect(lifted?.index, state) {
        if (lifted == null) return@LaunchedEffect
        val edge = with(density) { 60.dp.toPx() }
        val speed = with(density) { 520.dp.toPx() }
        var last = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val y = lifted?.center ?: break
            val end = state.layoutInfo.viewportSize.height
            val distance = when {
                y < edge -> y - edge
                y > end - edge -> y - end + edge
                else -> 0f
            }
            val elapsed = ((now - last) / 1_000_000_000f).coerceAtMost(.05f)
            if (distance != 0f) state.scrollBy(speed * elapsed * (distance / edge).coerceIn(-1f, 1f))
            last = now
        }
    }

    // The list owns the drag, so recycling its original row cannot end an edge scroll.
    Box(modifier.fillMaxWidth().clipToBounds().pointerInput(items, vibrate) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.uptimeMillis != handle.time) return@awaitEachGesture
            val index = handle.index
            val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            val row = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return@awaitEachGesture
            val offset = row.offset + row.size / 2f - down.position.y
            if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            lifted = Drag(index, press.position.y + offset, row.size)
            try {
                while (true) {
                    val pointer = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == press.id } ?: break
                    if (pointer.isConsumed) break
                    pointer.consume()
                    val y = (pointer.position.y + offset).coerceIn(0f, size.height.toFloat())
                    if (!pointer.pressed) {
                        val target = state.closest(y)
                        if (target != null && target != index) move(index, target)
                        break
                    }
                    lifted = Drag(index, y, row.size)
                }
            } finally {
                lifted = null
            }
        }
    }) {
        LazyColumn(Modifier.fillMaxSize(), state) {
            itemsIndexed(items) { index, item ->
                val from = lifted?.index
                Box(Modifier.background(if (index == current) colors.primaryContainer else colors.background)) {
                    Box(Modifier.graphicsLayer { alpha = if (from == index) 0f else 1f }) {
                        val credit = if (index == suggested) "Autoplay · " + item.artist else item.credit
                        TrackRow(item, subtitle = credit, tail = {
                            if (items.size > 1) {
                                val choices = remember(index, current, items.size) { moves(index, current, items.lastIndex) }
                                ReorderHandle(item.title, index, choices, handle) { move(index, it) }
                            }
                            if (remove != null) Action(R.drawable.ic_close, "Remove " + item.title, size = 18.dp) { remove(index) }
                        }) { jump(index) }
                    }
                    if (drop == index && from != null && from != index)
                        HorizontalDivider(Modifier.align(if (index < from) Alignment.TopCenter else Alignment.BottomCenter),
                            thickness = 3.dp, color = colors.primary)
                }
            }
        }
        lifted?.let { drag ->
            Box(Modifier.offset { IntOffset(0, (drag.center - drag.height / 2f).roundToInt()) }
                .background(colors.surfaceContainerHigh).clearAndSetSemantics {}) {
                TrackRow(items[drag.index], tail = {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_move, tint = colors.primary) }
                    if (remove != null) Spacer(Modifier.width(48.dp))
                }) {}
            }
        }
    }
}

@Composable
private fun ReorderHandle(title: String, index: Int, choices: List<Move>, handle: HandlePress, move: (Int) -> Unit) {
    var menu by remember(index, title) { mutableStateOf(false) }
    Box(Modifier.size(48.dp).pointerInput(index) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            handle.index = index
            handle.time = down.uptimeMillis
        }
    }.clickable(role = Role.Button, onClickLabel = "Show move options") { menu = true }
        .semantics {
            contentDescription = "Reorder $title"
            customActions = choices.map { CustomAccessibilityAction(it.label) { move(it.index); true } }
        }, contentAlignment = Alignment.Center) {
        Glyph(R.drawable.ic_move, size = 20.dp)
        DropdownMenu(menu, { menu = false }) {
            for (choice in choices) DropdownMenuItem(text = { Text(choice.label) },
                leadingIcon = { Glyph(choice.icon, size = 20.dp) },
                onClick = {
                    menu = false
                    move(choice.index)
                })
        }
    }
}
