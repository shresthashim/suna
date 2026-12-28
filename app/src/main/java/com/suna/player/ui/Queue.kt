package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
    val queue = model.state.queue
    val state = rememberLazyListState(model.state.index.coerceAtLeast(0))
    var dragIndex by remember { mutableIntStateOf(-1) }
    var translation by remember { mutableFloatStateOf(0f) }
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
            Small((model.state.index + 1).toString() + " of " + queue.size + " · Hold the handle to reorder",
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            LazyColumn(Modifier.weight(1f), state) {
                itemsIndexed(queue) { index, item ->
                    val selected = index == model.state.index
                    val dragging = dragIndex == index
                    fun move(delta: Int): Boolean {
                        val to = index + delta
                        if (to !in queue.indices) return false
                        engine.player.moveMediaItem(index, to)
                        return true
                    }
                    Box(Modifier.zIndex(if (dragging) 2f else 0f)
                        .graphicsLayer { translationY = if (dragging) translation else 0f }
                        .background(if (dragging) colors.surfaceContainerHigh else if (selected) colors.primaryContainer else colors.background)) {
                        TrackRow(item, tail = {
                            Box(Modifier.size(48.dp).semantics {
                                contentDescription = "Reorder " + item.title
                                customActions = listOf(CustomAccessibilityAction("Move up") { move(-1) },
                                    CustomAccessibilityAction("Move down") { move(1) })
                            }.pointerInput(index, queue) {
                                detectDragGesturesAfterLongPress(onDragStart = {
                                    dragIndex = index; translation = 0f
                                }, onDragEnd = {
                                    val current = state.layoutInfo.visibleItemsInfo.find { it.index == index }
                                    if (current != null) {
                                        val center = current.offset + current.size / 2 + translation
                                        val nearest = state.layoutInfo.visibleItemsInfo.minByOrNull {
                                            kotlin.math.abs(it.offset + it.size / 2 - center)
                                        }
                                        if (nearest != null) move(nearest.index - index)
                                    }
                                    dragIndex = -1
                                    translation = 0f
                                }, onDragCancel = { dragIndex = -1 }) { event, delta ->
                                    event.consume()
                                    translation += delta.y
                                }
                            }, contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_move, size = 20.dp) }
                            Action(R.drawable.ic_close, "Remove " + item.title, size = 18.dp) {
                                engine.player.removeMediaItem(index)
                            }
                        }) { engine.jump(index) }
                    }
                }
            }
            if (model.current != null) MiniPlayer()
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
            Action(R.drawable.ic_folder, "Load local lyrics") { model.fileAction = FileAction.Lyrics }
        }
        TrackRow(item, tail = {
            PlayButton(model.state.playing, 48.dp, model.state.loading, click = engine::toggle)
        }) { engine.toggle() }
        if (lines.isEmpty()) {
            Empty("No lyrics in this file", "Choose an LRC file for synchronized lyrics or a plain text file.",
                "Choose lyrics") { model.fileAction = FileAction.Lyrics }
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
