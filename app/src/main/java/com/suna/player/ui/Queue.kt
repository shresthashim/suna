package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.design.*
import com.suna.player.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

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

@Composable
fun LyricsScreen() {
    val model = ui
    val engine = model.engine ?: return
    val item = model.current ?: return
    val tags by engine.tags.collectAsStateWithLifecycle()
    val clock by engine.clock.collectAsStateWithLifecycle()
    val sidecar by remember(item.uri) { model.dao.observeLyrics(item.uri) }.collectAsStateWithLifecycle(null)
    val lines by produceState(emptyList<Lyric>(), sidecar, tags.lyrics) {
        value = withContext(Dispatchers.Default) { parseLyrics(sidecar?.lyrics ?: tags.lyrics.orEmpty()) }
    }
    val state = rememberLazyListState()
    val active = lines.activeLyric(clock.position)
    LaunchedEffect(active) {
        if (active >= 0 && !state.isScrollInProgress) state.animateScrollToItem((active - 1).coerceAtLeast(0))
    }
    Column(Modifier.fillMaxSize()) {
        Header("Lyrics", model::back) {
            Action(R.drawable.ic_folder, "Load local lyrics") { model.choose(FileAction.Lyrics) }
        }
        TrackRow(item, tail = {
            PlayButton(model.state.showPause, 48.dp, model.state.loading, click = engine::toggle)
        }) { engine.toggle() }
        if (lines.isEmpty()) {
            Empty("No lyrics in this file", "Choose an LRC file for synchronized lyrics or a plain text file.",
                "Choose lyrics") { model.choose(FileAction.Lyrics) }
        } else {
            LazyColumn(Modifier.weight(1f), state, contentPadding = PaddingValues(vertical = 40.dp)) {
                itemsIndexed(lines) { index, line ->
                    Text(line.text, style = type.headlineSmall, modifier = Modifier.fillMaxWidth()
                        .clickable(enabled = line.atMs != null) { line.atMs?.let(engine::seek) }
                        .padding(horizontal = 24.dp, vertical = 12.dp), textAlign = TextAlign.Start,
                        color = when {
                            active == index -> colors.primary
                            line.atMs == null -> colors.onSurface
                            else -> colors.onSurfaceVariant
                        })
                }
            }
        }
    }
}
