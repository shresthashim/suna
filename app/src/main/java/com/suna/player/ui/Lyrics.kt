package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.*
import com.suna.player.playback.Engine
import kotlinx.coroutines.*

internal data class Words(val lines: List<Lyric>, val fromService: Boolean)

@Composable
internal fun songWords(item: Item, engine: Engine): Words = key(item.uri) {
    val model = ui
    val tags by engine.tags.collectAsStateWithLifecycle()
    val local by remember { model.dao.observeLyrics(item.uri) }.collectAsStateWithLifecycle(null)
    val fetched by model.catalog.onlineLyrics.collectAsStateWithLifecycle()
    val available = local?.lyrics ?: tags.lyrics?.takeIf { it.isNotBlank() }
    val online = fetched?.takeIf { model.options[Pref.online] && it.uri == item.uri }
    val raw = available ?: online?.text
    val lines by produceState(emptyList<Lyric>(), raw) {
        value = if (raw.isNullOrBlank()) emptyList() else withContext(Dispatchers.Default) { parseLyrics(raw) }
    }
    Words(lines, online != null && available == null)
}

@Composable
internal fun LyricPreview(lines: List<Lyric>, engine: Engine) {
    val model = ui
    if (lines.firstOrNull()?.atMs == null) return
    val clock by engine.clock.collectAsStateWithLifecycle()
    val index = lines.activeLyric(clock.position).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer)
        .clickable(onClickLabel = "Open lyrics") { model.go(Page.Lyrics) }.padding(14.dp)) {
        // Keep the transport controls still as lyrics advance, including on the last line.
        val last = index == lines.lastIndex && index > 0
        if (last) Small(lines[index - 1].text, Modifier.padding(bottom = 4.dp))
        Line(lines[index].text, style = type.titleMedium, color = colors.primary)
        lines.getOrNull(index + 1)?.let { Small(it.text, Modifier.padding(top = 4.dp)) }
    }
}

@Composable
fun LyricsScreen() {
    val model = ui
    val item = model.current ?: return
    val engine = model.engine ?: return
    val words = songWords(item, engine)
    Column(Modifier.fillMaxSize()) {
        Header("Lyrics", model::back) {
            Action(R.drawable.ic_folder, "Load local lyrics") { model.choose(FileAction.Lyrics) }
        }
        TrackRow(item, tail = {
            PlayButton(model.state.showPause, 48.dp, model.state.loading, click = engine::toggle)
        }) { engine.toggle() }
        if (words.lines.isEmpty()) {
            if (item.online && model.options[Pref.online] && !item.needsDetails) OnlineLyrics(item)
            else Empty("No lyrics in this file", "Choose an LRC file for synchronized lyrics or a plain text file.",
                "Choose lyrics") { model.choose(FileAction.Lyrics) }
        } else {
            if (words.fromService) Row(Modifier.fillMaxWidth().padding(horizontal = edge),
                verticalAlignment = Alignment.CenterVertically) {
                Small("LRCLIB · this session", Modifier.weight(1f), max = 2)
                TextButton({ model.catalog.onlineLyrics.value = null }) { Text("Remove") }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                if (maxWidth >= 680.dp && item.video && !model.state.listen) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).padding(start = edge).aspectRatio(16 / 9f)
                            .clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
                            VideoSurface(Modifier.fillMaxSize(), 0, Page.Lyrics)
                        }
                        LyricList(words.lines, engine, Modifier.weight(1f))
                    }
                } else LyricList(words.lines, engine, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun OnlineLyrics(item: Item) {
    val model = ui
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(edge),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Lyrics for this song", style = type.titleLarge)
        Text("Look up this song on LRCLIB using its online title and artist. Lyrics stay in memory for this session. You can also open an LRC or text file.",
            color = colors.onSurfaceVariant, style = type.bodyMedium)
        if (model.lookingUp == item.uri) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Small("Looking for lyrics…")
        } else Button({ model.lookup(item) }) { Text("Look up lyrics") }
        OutlinedButton({ model.choose(FileAction.Lyrics) }) { Text("Choose lyrics") }
    }
}

@Composable
private fun LyricList(lines: List<Lyric>, engine: Engine, modifier: Modifier) {
    val clock by engine.clock.collectAsStateWithLifecycle()
    val active = lines.activeLyric(clock.position)
    val state = rememberLazyListState()
    val animate = LocalMotion.current
    LaunchedEffect(active, lines) {
        if (active >= 0 && !state.isScrollInProgress) {
            val index = (active - 1).coerceAtLeast(0)
            if (animate) state.animateScrollToItem(index) else state.scrollToItem(index)
        }
    }
    LazyColumn(modifier, state, contentPadding = PaddingValues(vertical = 28.dp)) {
        itemsIndexed(lines) { index, line ->
            Text(line.text, style = type.headlineSmall, modifier = Modifier.fillMaxWidth()
                .clickable(enabled = line.atMs != null) { line.atMs?.let(engine::seek) }
                .padding(horizontal = 24.dp, vertical = 12.dp),
                color = when {
                    active == index -> colors.primary
                    line.atMs == null -> colors.onSurface
                    else -> colors.onSurfaceVariant
                })
        }
    }
}
