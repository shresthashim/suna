package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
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
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.Query
import com.suna.player.domain.searchable
import kotlinx.coroutines.*

private val categories = listOf("All", "Songs", "Music videos", "Videos", "Albums", "Artists",
    "Genres", "Folders", "Playlists", "Favorites")
private val withDownloads = categories.take(2) + "Downloads" + categories.drop(2)
private val groupings = setOf("Albums", "Artists", "Genres", "Folders", "Playlists")
val sortOptions = listOf("Newest", "Title", "Artist", "Longest", "Shortest", "Most played")

private data class Group(val key: String, val name: String, val rows: List<Item>, val mix: Mix? = null)
private data class Result(val items: List<Item> = emptyList(), val groups: List<Group> = emptyList())

private fun groups(items: List<Item>, kind: String, saved: Set<String>) = items.groupBy {
    when (kind) {
        "Albums" -> it.album
        "Artists" -> it.artist
        "Genres" -> it.media.genre.ifBlank { "Unclassified" }
        else -> it.media.folder
    }
}.map { (k, v) -> Group(k, k.ifBlank { "Shared storage" }, v) }
    .sortedWith(compareByDescending<Group> { it.key in saved }.thenBy { it.name.lowercase() })

private fun ordered(rows: List<Item>, sort: String) = when (sort) {
    "Title" -> rows.sortedBy { it.title.lowercase() }
    "Artist" -> rows.sortedBy { it.artist.lowercase() }
    "Longest" -> rows.sortedByDescending(Item::duration)
    "Shortest" -> rows.sortedBy(Item::duration)
    "Most played" -> rows.sortedByDescending { it.mark.plays }
    else -> rows
}

@Composable
private fun LayoutToggle(grid: Boolean) {
    val model = ui
    Action(if (grid) R.drawable.ic_rows else R.drawable.ic_grid, if (grid) "List view" else "Grid view") {
        model.set(Pref.grid, !grid)
    }
}

@Composable
fun Browser(route: Route, twoColumns: Boolean) {
    val model = ui
    val search = route.page == Page.Search
    val detail = route.page == Page.Collection
    val lists = route.page == Page.Playlists
    val text = if (search) model.query else ""
    val cat = when {
        detail -> route.title
        lists -> "Playlists"
        search -> model.searchType
        else -> model.category
    }
    val savedPref = if (cat == "Artists") Pref.savedArtists else Pref.savedAlbums
    val saved = if (cat in setOf("Albums", "Artists")) model.options[savedPref] else emptySet()
    val mix = if (cat == "Playlist") model.mixes.find { it.id == route.key } else null
    val grouped = !detail && cat in groupings
    val grid = model.options[Pref.grid]
    val data = model.library
    val sort = model.options[Pref.sort]
    val mixes = model.mixes
    val entries = model.entries
    val result by produceState(Result(), route, cat, text, sort, data, mixes, entries, saved) {
        value = withContext(Dispatchers.Default) {
            val query = Query(text)
            val rows = when {
                cat == "Playlist" -> entries[route.key].orEmpty().mapNotNull { data.byId[it.uri] }
                grouped -> data.items
                else -> collection(data.items, cat, route.key, data.history)
            }
            val matches = if (text.isBlank()) rows else rows.filterIndexed { index, item ->
                if (index % 128 == 0) ensureActive()
                query.matches(item.terms)
            }
            val buckets = when {
                cat == "Playlists" || search && cat == "All" && text.isNotBlank() -> mixes
                    .filter { query.matches(searchable(it.name)) }.map { playlist ->
                        Group(playlist.id, playlist.name,
                            entries[playlist.id].orEmpty().mapNotNull { data.byId[it.uri] }, playlist)
                    }
                grouped -> groups(matches, cat, saved)
                else -> emptyList()
            }
            Result(if (detail) matches else ordered(matches, sort), buckets)
        }
    }
    val rows = result.items
    val savedCount = if (mix == null) 0 else entries[mix.id].orEmpty().size
    val count = if (grouped) result.groups.size else rows.size
    val title = when {
        cat == "Playlist" -> mix?.name ?: "Playlist"
        detail -> route.key.ifBlank { route.title }
        else -> route.page.name
    }
    val selecting = model.chosen.isNotEmpty()
    val showRecent = search && text.isBlank() && cat == "All"
    val columns = when {
        grid -> GridCells.Adaptive(if (largeText) 186.dp else 144.dp)
        twoColumns -> GridCells.Fixed(2)
        else -> GridCells.Fixed(1)
    }
    val state = rememberLazyGridState()
    LaunchedEffect(cat, text, sort) { if (state.firstVisibleItemIndex > 0) state.scrollToItem(0) }
    Column(Modifier.fillMaxSize()) {
        if (selecting) SelectionBar(rows, mix)
        else Header(title, if (detail) model::back else null) {
            if (search && !model.options[Pref.online]) Pill("Online", false, R.drawable.ic_radio, compact = true) { model.go(Page.Online) }
            if (cat == "Playlist" && mix != null) {
                Action(R.drawable.ic_plus, "Add to this playlist") { model.go(Page.AddMedia, key = mix.id) }
                Action(R.drawable.ic_more, "Playlist options") { model.showMix(mix) }
            }
            if (cat == "Playlists") {
                Action(R.drawable.ic_download, "Import playlist") { model.choose(FileAction.Import) }
                Action(R.drawable.ic_plus, "Create playlist") { model.create() }
            }
            if (detail && cat in listOf("Artists", "Albums")) {
                val favorite = route.key in saved
                Action(if (favorite) R.drawable.ic_liked else R.drawable.ic_heart, "Favorite collection", active = favorite) {
                    model.toggle(savedPref, route.key)
                }
            }
            if (!detail && !grouped && !showRecent) Action(R.drawable.ic_sort, "Sort") { model.panel = Panel.Sort }
            if (!showRecent && mix == null) LayoutToggle(grid)
            if (route.page == Page.Library) Action(R.drawable.ic_refresh, "Refresh") { model.catalog.scan(true) }
        }

        if (search && !selecting) {
            val focus = LocalFocusManager.current
            OutlinedTextField(text, { model.query = it.take(180) }, Modifier.fillMaxWidth().padding(horizontal = edge),
                leadingIcon = { Glyph(R.drawable.ic_search) }, trailingIcon = {
                    if (text.isNotEmpty()) Action(R.drawable.ic_close, "Clear search") { model.query = "" }
                }, placeholder = { Text("Songs, videos, artists, files…", style = type.bodyMedium) },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { model.rememberSearch(); focus.clearFocus() }))
            Spacer(Modifier.height(8.dp))
        }
        if (!detail && !lists && !selecting) {
            LazyRow(contentPadding = PaddingValues(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(if (data.hasDownloads || cat == "Downloads") withDownloads else categories) { category ->
                    Pill(category, category == cat) {
                        if (search) model.searchType = category else model.category = category
                    }
                }
            }
        }
        if (showRecent && !selecting) {
            LazyColumn(Modifier.weight(1f)) {
                val recent = model.options[Pref.searches].lines().filter(String::isNotEmpty)
                if (recent.isNotEmpty()) {
                    item { Section("Recent searches") }
                    items(recent) { q -> RowAction(q, R.drawable.ic_history) { model.query = q } }
                    item { TextButton({ model.set(Pref.searches, "") }, Modifier.padding(horizontal = 8.dp)) { Text("Clear searches") } }
                }
                item { Section("Browse") }
                items(listOf("Favorites", "Recently added", "Most played", "Music videos", "Unplayed")) { group ->
                    RowAction(group, R.drawable.ic_wave) { model.go(Page.Collection, group) }
                }
            }
            return@Column
        }

        LazyVerticalGrid(columns, state = state, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = if (grid) edge else 0.dp, end = if (grid) edge else 0.dp,
                top = 8.dp, bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(if (grid) 14.dp else 0.dp)) {
            if (cat == "Playlists" && !search && count > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    RowAction("New playlist", R.drawable.ic_plus, "Mix songs and videos") { model.create() }
                }
            }
            if (count == 0 && result.groups.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                val hint = mediaHint(cat, model.access, data)
                if (!model.scan.busy && data.ready) when {
                    search && text.isNotBlank() -> Empty("No matches", "Try a shorter name or another filter.")
                    lists || cat == "Playlists" -> Empty("Make your first mix", "Pick songs and videos, then put them in your own order.",
                        "New playlist") { model.create() }
                    mix != null && !model.options[Pref.online] && entries[mix.id].orEmpty().any { isStreamUri(it.uri) } ->
                        Empty("Online music is off", "Your playlist is saved. Enable online music to play its streams.",
                            "Online music") { model.go(Page.Online) }
                    mix != null && savedCount > 0 -> Empty("Recordings unavailable",
                        "This playlist is saved. Reconnect your drive or check access and library filters.",
                        "Manage library") { model.go(Page.Storage) }
                    mix != null -> Empty("Nothing in this playlist", "Pick songs and videos from your library.",
                        "Add recordings") { model.go(Page.AddMedia, key = mix.id) }
                    model.library.items.isEmpty() && model.scan.offlineTrees.isNotEmpty() -> DisconnectedDrive()
                    hint != null -> EmptyMedia(hint)
                    cat == "Downloads" -> Empty("No downloads here", "Songs saved to $MUSIC_DOWNLOADS appear here.")
                    model.library.items.isEmpty() -> Empty("No media here", "Choose folders, permissions or filters.",
                        "Manage library") { model.go(Page.Storage) }
                    cat == "Favorites" -> Empty("No favorites yet", "Tap the heart on a song or video to find it here.")
                    cat in listOf("History", "Recently played", "Most played") && !model.options[Pref.history] ->
                        Empty("History is off", "Suna won’t save your plays while Remember history is off.",
                            "Privacy settings") { model.go(Page.Data) }
                    else -> Empty("Nothing here yet", "This view fills as you listen and organize your library.")
                }
            }
            if (detail && rows.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (cat in setOf("Albums", "Artists", "Playlist", "Folders")) {
                        Cover(rows.first(), Modifier.size(164.dp), radius = if (cat == "Artists") 82.dp else 16.dp,
                            pixels = 512, custom = mix?.cover, fallback = when (cat) {
                                "Artists" -> R.drawable.artist_sleeve
                                "Playlist" -> R.drawable.playlist_sleeve
                                else -> R.drawable.album_sleeve
                            })
                        val pending = rows.count(Item::needsDetails)
                        val summary = if (pending > 0) quantity(R.plurals.items, rows.size) + " · " +
                            (if (pending == 1) "1 saved stream" else "$pending saved streams")
                            else if (rows.size < savedCount) "${rows.size} of $savedCount available"
                            else quantity(R.plurals.items, rows.size) + " · " + rows.sumOf(Item::duration) / 60000 + " min"
                        if (mix == null) Small(summary, Modifier.padding(top = 12.dp))
                        else Row(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = if (grid) 0.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            if (rows.size > 1) Action(R.drawable.ic_move, "Reorder playlist") {
                                model.go(Page.OrderPlaylist, key = mix.id)
                            } else Spacer(Modifier.width(48.dp))
                            Small(summary, Modifier.weight(1f, fill = false), max = 2)
                            LayoutToggle(grid)
                        }
                        if (pending > 0) {
                            if (model.online.refreshing) LinearProgressIndicator(Modifier.padding(horizontal = edge).fillMaxWidth())
                            else TextButton({ model.online.refresh(rows) }) {
                                Glyph(R.drawable.ic_refresh, size = 18.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Refresh saved titles")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = if (grid) 0.dp else edge),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val padding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        Button({ model.play(rows) }, Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = padding) {
                            if (!largeText) { Glyph(R.drawable.ic_play, size = 18.dp); Spacer(Modifier.width(8.dp)) }
                            Text("Play")
                        }
                        OutlinedButton({ model.play(rows, shuffle = true) }, Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = padding) {
                            if (!largeText) { Glyph(R.drawable.ic_shuffle, size = 18.dp); Spacer(Modifier.width(8.dp)) }
                            Text("Shuffle")
                        }
                    }
                }
            }
            if (!detail && count > 0 && !selecting) item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = if (grid) 0.dp else edge),
                    verticalAlignment = Alignment.CenterVertically) {
                    Small(quantity(if (grouped) R.plurals.collections else R.plurals.items, count),
                        Modifier.weight(1f))
                    if (!grouped) TextButton({ model.play(rows, shuffle = true) }) {
                        Glyph(R.drawable.ic_shuffle, size = 20.dp); Spacer(Modifier.width(8.dp)); Text("Shuffle")
                    }
                }
            }
            items(result.groups, key = { "group" + it.key }) { group ->
                val fallback = when {
                    group.mix != null -> R.drawable.playlist_sleeve
                    cat == "Artists" -> R.drawable.artist_sleeve
                    else -> R.drawable.album_sleeve
                }
                val first = group.rows.firstOrNull()
                val total = group.mix?.let { entries[it.id].orEmpty().size } ?: 0
                val subtitle = when {
                    group.rows.size < total -> "${group.rows.size} of $total available"
                    group.mix != null -> "Playlist · " + quantity(R.plurals.items, group.rows.size)
                    else -> quantity(R.plurals.items, group.rows.size)
                }
                val open = {
                    if (search) model.rememberSearch()
                    model.go(Page.Collection, if (group.mix != null) "Playlist" else cat, group.key)
                }
                val long: () -> Unit = {
                    if (group.mix != null) model.showMix(group.mix) else model.addTo(group.rows)
                }
                if (grid) Tile(first, Modifier.fillMaxWidth(), group.name, subtitle, custom = group.mix?.cover,
                    fallback = fallback, artist = cat == "Artists", onLong = long, click = open)
                else Row(Modifier.fillMaxWidth().combinedClickable(onLongClick = long, onClick = open)
                    .padding(horizontal = edge, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Cover(first, Modifier.size(56.dp), radius = if (cat == "Artists") 28.dp else 8.dp,
                        custom = group.mix?.cover, fallback = fallback)
                    Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
                        Line(group.name)
                        Small(subtitle)
                    }
                    when {
                        group.mix != null -> Action(R.drawable.ic_more, "Playlist options", click = long)
                        group.key in saved -> Glyph(R.drawable.ic_liked, "Favorite", 20.dp, colors.primary)
                        else -> Glyph(R.drawable.ic_right, size = 20.dp, tint = colors.onSurfaceVariant)
                    }
                }
            }
            if (!grouped) itemsIndexed(rows, key = { _, item -> item.uri }) { i, item ->
                val click = {
                    if (selecting) model.select(item) else {
                        if (search) model.rememberSearch()
                        model.play(rows, i)
                    }
                }
                val selected = item.uri in model.chosen
                if (grid) Tile(item, Modifier.fillMaxWidth(), selected = selected, onLong = { model.select(item) }, click = click)
                else TrackRow(item, selected, selecting, long = { model.select(item) }, click = click)
            }
        }
    }
}

@Composable
private fun SelectionBar(rows: List<Item>, mix: Mix?) {
    val model = ui
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Action(R.drawable.ic_close, "Cancel selection") { model.chosen = emptySet() }
        Line(model.chosen.size.toString(), Modifier.weight(1f))
        Action(R.drawable.ic_tick, "Select all") { model.chosen = rows.mapTo(hashSetOf(), Item::uri) }
        Action(R.drawable.ic_plus, "Add to playlist") { model.addTo(rows.filter { it.uri in model.chosen }) }
        Action(R.drawable.ic_more, "Selection options") {
            model.pendingItems = rows.filter { it.uri in model.chosen }
            model.pickedMix = mix
            model.panel = Panel.Batch
        }
    }
}
