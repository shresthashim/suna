package com.suna.player.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.Entry
import com.suna.player.data.Item
import com.suna.player.data.Suggestion
import com.suna.player.data.playlistSuggestions
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class PlaylistDraft {
    val query = mutableStateOf("")
    val category = mutableStateOf("All")
    val selected = mutableStateOf(emptySet<String>())
    val saving = mutableStateOf(false)
    val suggest = mutableStateOf(true)
}

@Composable
fun AddMedia(origin: Route) {
    val id = origin.key
    val model = ui
    val mix = model.mixes.firstOrNull { it.id == id }
    val entries = model.entries[id].orEmpty()
    val library = model.library
    val focus = LocalFocusManager.current
    var query by origin.additions.query
    var category by origin.additions.category
    var selected by origin.additions.selected
    var saving by origin.additions.saving
    var suggest by origin.additions.suggest
    val matches by produceState<List<Item>?>(null, entries, library, query, category) {
        value = withContext(Dispatchers.Default) {
            val existing = entries.mapTo(hashSetOf(), Entry::uri)
            val filter = Query(query)
            library.items.filterIndexed { index, item ->
                if (index % 128 == 0) ensureActive()
                item.uri !in existing && when (category) {
                    "Songs" -> !item.video
                    "Videos" -> item.video
                    "Favorites" -> item.mark.favorite
                    else -> true
                } && (query.isBlank() || filter.matches(item.terms))
            }
        }
    }
    val suggestions by produceState(emptyList<Suggestion>(), matches, entries, library, suggest, category, query) {
        val candidates = matches
        value = if (!suggest || candidates == null || category != "All" || query.isNotBlank()) emptyList()
        else withContext(Dispatchers.Default) {
            playlistSuggestions(candidates, entries.mapNotNull { library.byId[it.uri] }, library.history)
        }
    }
    val list = rememberLazyListState()
    LaunchedEffect(query, category) { list.scrollToItem(0) }

    fun save() {
        if (mix == null || selected.isEmpty() || saving) return
        focus.clearFocus()
        val selection = selected
        saving = true
        model.catalog.task("Couldn't add those recordings") {
            try {
                val available = selection.filter(library.byId::containsKey)
                model.dao.add(id, available)
                withContext(Dispatchers.Main) {
                    if (model.route === origin) model.back()
                    model.catalog.report(if (available.size == selection.size) "Added to " + mix.name
                        else "Some files are no longer available")
                }
            } finally {
                withContext(Dispatchers.Main) { saving = false }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Header(mix?.name ?: "Add recordings", model::back) {
            Button(::save, enabled = selected.isNotEmpty() && !saving,
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (selected.isEmpty()) "Add" else "Add " + selected.size, maxLines = 1)
            }
        }
        OutlinedTextField(query, { query = it.take(180) }, Modifier.fillMaxWidth().padding(horizontal = edge),
            leadingIcon = { Glyph(R.drawable.ic_search) }, trailingIcon = {
                if (query.isNotEmpty()) Action(R.drawable.ic_close, "Clear search") { query = "" }
            }, placeholder = { Text(if (largeText) "Search" else "Search your library", style = type.bodyMedium) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }))
        LazyRow(contentPadding = PaddingValues(horizontal = edge, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Songs", "Videos", "Favorites")) { name ->
                Pill(name, category == name) { category = name; focus.clearFocus() }
            }
        }
        val rows = matches
        when {
            rows == null || !library.ready || (rows.isEmpty() && model.scan.busy) ->
                LinearProgressIndicator(Modifier.fillMaxWidth())
            rows.isEmpty() -> {
                val hint = mediaHint(category, model.access, library)
                when {
                    query.isNotBlank() -> Empty("No matches", "Try another search or switch to All.")
                    library.items.isEmpty() && model.scan.offlineTrees.isNotEmpty() -> DisconnectedDrive()
                    hint != null -> EmptyMedia(hint)
                    library.items.isEmpty() -> Empty("No recordings yet", "Choose a folder to start building your playlist.",
                        "Manage library") { model.go(Page.Storage) }
                    category == "All" -> Empty("All caught up", "This playlist already includes every recording in your library.")
                    category == "Favorites" -> Empty("No favorites to add", "Switch to All to see other recordings.")
                    else -> Empty("All caught up", "This playlist already includes all your ${category.lowercase()}.")
                }
            }
            else -> {
                Row(Modifier.padding(horizontal = edge).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Small(quantity(R.plurals.items, rows.size), Modifier.weight(1f))
                    TextButton({ selected = selected + rows.map(Item::uri) }, enabled = !saving) { Text("Select all") }
                    if (selected.isNotEmpty()) {
                        if (largeText) Action(R.drawable.ic_close, "Clear selection", enabled = !saving) { selected = emptySet() }
                        else TextButton({ selected = emptySet() }, enabled = !saving) { Text("Clear") }
                    }
                }
                val reasons = remember(suggestions) { suggestions.associate { it.item.uri to it.why } }
                val ordered = remember(rows, suggestions) {
                    if (reasons.isEmpty()) rows else rows.filter { it.uri in reasons }.sortedBy { row ->
                        suggestions.indexOfFirst { it.item.uri == row.uri }
                    } + rows.filterNot { it.uri in reasons }
                }
                LazyColumn(Modifier.weight(1f), list, contentPadding = PaddingValues(bottom = 16.dp)) {
                    if (reasons.isNotEmpty()) item("suggestions") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = edge), verticalAlignment = Alignment.CenterVertically) {
                            Line("Suggested for this mix", Modifier.weight(1f), type.titleMedium, max = 2)
                            TextButton({ suggest = false }) { Text("Hide") }
                        }
                    }
                    itemsIndexed(ordered, key = { _, item -> item.uri }) { index, item ->
                        if (reasons.isNotEmpty() && index == reasons.size) {
                            Small("Your library", Modifier.padding(horizontal = edge, vertical = 12.dp))
                        }
                        val checked = item.uri in selected
                        val toggle = {
                            focus.clearFocus()
                            if (!saving) selected = if (checked) selected - item.uri else selected + item.uri
                        }
                        val reason = reasons[item.uri]
                        TrackRow(item, checked, selecting = true, long = toggle, click = toggle,
                            subtitle = if (reason == null) item.credit else reason + " · " + item.artist)
                    }
                }
            }
        }
    }
}

@Composable
fun OrderPlaylist(id: String) {
    val model = ui
    val mix = model.mixes.firstOrNull { it.id == id }
    val rows = remember(model.entries[id], model.library) { model.playlistItems(id) }
    val list = rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        Header(mix?.name ?: "Reorder playlist", model::back) {
            Action(R.drawable.ic_tick, "Done reordering", click = model::back)
        }
        Small("Tap a handle or hold and drag. Changes save to the playlist as you move tracks.",
            Modifier.padding(horizontal = edge, vertical = 8.dp), max = 5)
        QueueList(rows, -1, list, Modifier.weight(1f), jump = { model.play(rows, it) },
            move = { from, to ->
                model.catalog.task("Couldn't move that recording") {
                    val visible = rows.mapTo(hashSetOf(), Item::uri)
                    if (!model.dao.moveInPlaylist(id, rows[from].uri, rows[to].uri, visible))
                        model.catalog.report("The playlist changed. Choose the track again.")
                }
            }, remove = null)
    }
}
