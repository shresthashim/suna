package com.suna.player.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.formatTime
import com.suna.player.online.Discovery
import com.suna.player.online.Scope
import kotlinx.coroutines.*

@Composable
internal fun Versions(uri: String) {
    val model = ui
    val current = model.current
    val index = remember(uri) { model.state.index }
    Column(Modifier.fillMaxSize()) {
        Header("Other versions", model::back)
        if (current == null || current.uri != uri || model.state.index != index) {
            Empty("The song changed", "Open the options for the current song to find other versions.",
                "Go back", model::back)
            return@Column
        }
        val available = if (current.online) emptyList() else model.library.items
        var reload by remember { mutableIntStateOf(0) }
        var error by remember { mutableStateOf(false) }
        val options by produceState<List<Item>?>(null, current.media, available, reload) {
            error = false
            value = null
            try {
                val tracks = if (current.online) {
                    // Only enter this branch from a tap on a provider song. Exclude user edits.
                    val title = versionTitle(current.media.title)
                    val hits = withTimeoutOrNull(20_000) {
                        model.app.music.discover(Discovery.Search(title.take(120), Scope.Songs, current.provider)).songs
                    }
                    ensureActive()
                    if (hits == null || !model.app.onlineEnabled) throw java.io.IOException()
                    model.catalog.rememberDetails(hits)
                    hits.map(StreamResult::item)
                } else available
                value = withContext(Dispatchers.Default) { versionsOf(current, tracks) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (isActive) error = true
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Small("Current version", Modifier.padding(horizontal = edge, vertical = 6.dp))
                TrackRow(current, tail = { Glyph(R.drawable.ic_tick, size = 22.dp, tint = colors.primary) }) {
                    model.back()
                }
                Text("Choose a version to replace just this queue entry. Saved playlists stay the same.",
                    Modifier.padding(horizontal = edge, vertical = 12.dp), style = type.bodyMedium, color = colors.onSurfaceVariant)
            }
            val candidates = options
            when {
                error -> item { RowAction("Try again", R.drawable.ic_refresh, "Couldn’t load other versions.") { reload++ } }
                candidates == null -> item { LinearProgressIndicator(Modifier.padding(edge).fillMaxWidth()) }
                candidates.isEmpty() -> item {
                    RowAction("No other versions found", R.drawable.ic_music, if (current.online)
                        "No title and artist match in the current ${current.provider.label} results." else
                        "Suna looks for matching titles and artists on this device, including live and acoustic versions.")
                }
                else -> items(candidates, key = Item::uri) { item ->
                    val label = if (current.sameTiming(item)) "Keep position" else "Start at 0:00"
                    val source = if (item.online) item.album else item.media.folder.trimEnd('/').substringAfterLast('/')
                    TrackRow(item, subtitle = label + " · " + source, tail = {
                        Small(formatTime(item.duration), Modifier.padding(end = 10.dp))
                        Glyph(R.drawable.ic_right, size = 18.dp)
                    }, long = { model.track(item) }) {
                        val fresh = if (item.online) item else model.library.byId[item.uri]
                        if (fresh != null && model.engine?.switchVersion(index, uri, fresh) == true) {
                            model.back()
                            model.catalog.report("Switched to " + fresh.title)
                        } else model.catalog.report("This version is no longer available. Check your queue.")
                    }
                }
            }
        }
    }
}
