package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.design.*

@Composable
fun QueueScreen() {
    val model = ui
    val engine = model.engine ?: return
    val transport = model.state
    val order = transport.order
    val queue = remember(transport.queue, order) { transport.inPlayOrder() }
    val current = remember(transport.index, order) { transport.displayedIndex }
    val state = rememberLazyListState(current.coerceAtLeast(0))
    Column(Modifier.fillMaxSize()) {
        Header("Queue", model::back) {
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
        if (queue.isEmpty()) Empty("The queue is empty", "Play a song or add items from your library.")
        else {
            val instruction = if (queue.size > 1) " · Tap or hold a handle to move" else ""
            Small((current + 1).toString() + " of " + queue.size + (if (transport.shuffle) " · Shuffle" else "") + instruction,
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp), max = 3)
            QueueList(queue, current, state, Modifier.weight(1f),
                jump = { engine.jump(order.getOrNull(it) ?: it) }, move = engine::move,
                remove = { engine.player.removeMediaItem(order.getOrNull(it) ?: it) })
        }
    }
}
