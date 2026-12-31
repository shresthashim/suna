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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun LocalRadio(uri: String) {
    val model = ui
    val library = model.library
    val playlists = model.entries
    val seed = library.byId[uri]
    var dismissed by remember(uri) { mutableStateOf(emptySet<String>()) }
    val suggestions by produceState<List<Suggestion>?>(null, seed, library.items, playlists) {
        value = if (seed == null || seed.online) emptyList() else withContext(Dispatchers.Default) {
            localRadio(seed, library.items, playlists.values, limit = 60)
        }
    }
    val rows = suggestions?.filter { it.item.uri !in dismissed && it.item.uri in library.byId }?.take(24)
    Column(Modifier.fillMaxSize()) {
        Header("Song radio", model::back)
        if (seed == null) {
            Empty("Recording unavailable", "Check its folder or reconnect your storage.")
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                TrackRow(seed, subtitle = "Based on · " + seed.artist) { model.play(listOf(seed)) }
                if (rows == null) LinearProgressIndicator(Modifier.padding(edge).fillMaxWidth())
                else if (rows.isNotEmpty()) {
                    val playlist = rows.map { it.item }
                    val all = listOf(seed) + playlist
                    Small("From this device · " + quantity(R.plurals.items, playlist.size) + " after the first song",
                        Modifier.padding(horizontal = edge, vertical = 8.dp), max = 2)
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Play radio", true, R.drawable.ic_play, compact = true) { model.play(all) }
                        if (model.state.current != null) {
                            Pill("Play next", false, compact = true) { model.engine?.enqueue(playlist, next = true) }
                        }
                        Pill("Save playlist", false, compact = true) { model.create(all, seed.title + " radio") }
                    }
                } else if (dismissed.isEmpty()) {
                    Empty("No similar songs yet", "Radio looks for shared artists, genres, albums and playlists. Add more music or edit a recording’s local labels.")
                }
                if (dismissed.isNotEmpty()) {
                    TextButton({ dismissed = emptySet() }, Modifier.padding(horizontal = edge)) { Text("Restore skipped suggestions") }
                }
            }
            if (rows != null) itemsIndexed(rows, key = { _, suggestion -> suggestion.item.uri }) { index, row ->
                val track = row.item
                TrackRow(track, subtitle = row.why + " · " + track.artist,
                    tail = {
                        Action(R.drawable.ic_close, "Skip " + track.title + " in this mix") { dismissed = dismissed + track.uri }
                    }) { model.play(rows.map { it.item }, index) }
            }
        }
    }
}
