package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.playback.AutoplayStatus
import com.suna.player.playback.Transport

@Composable
fun QueueScreen() {
    val model = ui
    val engine = model.engine ?: return
    val transport = model.state
    val order = transport.order
    val queue = remember(transport.queue, order) { transport.inPlayOrder() }
    val current = remember(transport.index, order) { transport.displayedIndex }
    val state = rememberLazyListState(current.coerceAtLeast(0))
    val status by engine.autoplayStatus.collectAsState()
    val enabled = model.options[Pref.autoplay]
    val compact = LocalWindowInfo.current.containerDpSize.height < 460.dp || largeText
    Column(Modifier.fillMaxSize()) {
        Header("Queue", model::back) {
            if (compact) {
                Box(Modifier.size(48.dp).toggleable(enabled, role = Role.Switch) { model.set(Pref.autoplay, it) },
                    contentAlignment = Alignment.Center) {
                    Glyph(R.drawable.ic_infinity, "Infinite autoplay", tint = if (enabled) colors.primary else colors.onSurfaceVariant)
                }
            }
            if (queue.isNotEmpty()) {
                Action(R.drawable.ic_plus, "Save as playlist") { model.create(queue) }
                Action(R.drawable.ic_remove, "Clear queue") {
                    model.request = Request("Clear the queue?", "Playback will stop. Your files and playlists will stay here.",
                        button = "Clear") {
                        engine.player.clearMediaItems()
                        model.home(Page.Home)
                    }
                }
            }
        }
        if (!compact) AutoplayControl(transport, status, enabled)
        if (queue.isEmpty()) Empty("The queue is empty", "Play a song or add items from your library.")
        else {
            val instruction = if (queue.size > 1) " · Tap or hold a handle to move" else ""
            Small((current + 1).toString() + " of " + queue.size + (if (transport.shuffle) " · Shuffle" else "") + instruction,
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp), max = 3)
            QueueList(queue, current, state, Modifier.weight(1f),
                jump = { engine.jump(order.getOrNull(it) ?: it) }, move = engine::move,
                suggested = if (status == AutoplayStatus.Ready) queue.lastIndex else -1,
                remove = { engine.player.removeMediaItem(order.getOrNull(it) ?: it) })
        }
    }
}

@Composable
internal fun AutoplayControl(state: Transport, status: AutoplayStatus, enabled: Boolean) {
    val model = ui
    val online = state.queue.getOrNull(state.order.lastOrNull() ?: state.queue.lastIndex)?.online == true
    val hint = when {
        enabled && state.endOfTrack -> "Stops after this track"
        enabled && state.repeat != 0 -> "Paused while repeat is on"
        enabled && state.loopA != null -> "Paused while looping"
        enabled && status == AutoplayStatus.Looking -> "Finding your next song…"
        enabled && status == AutoplayStatus.Unavailable -> "Couldn’t load a suggestion"
        enabled && status == AutoplayStatus.Empty -> "No other songs available"
        enabled && status == AutoplayStatus.Dismissed -> "Next suggestion removed"
        online -> "Related songs will use data"
        else -> "Continue with music on this device"
    }
    val tint = if (enabled) colors.primary else colors.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.edge, vertical = 4.dp)
        .clip(RoundedCornerShape(20.dp)).background(if (enabled) colors.primaryContainer else colors.surfaceContainer)
        .toggleable(enabled, role = Role.Switch) { model.set(Pref.autoplay, it) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Glyph(R.drawable.ic_infinity, tint = tint, size = 28.dp)
        Column(Modifier.weight(1f)) {
            Text("Infinite autoplay", style = type.titleMedium)
            Text(hint, style = type.bodySmall, color = colors.onSurfaceVariant)
        }
        Switch(enabled, null)
    }
}
