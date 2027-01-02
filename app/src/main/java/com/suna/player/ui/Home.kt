package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.formatTime
import kotlinx.coroutines.*

val homeSections = listOf("Recently played", "Recommended songs", "Recently added", "Music videos", "Favorites",
    "In rotation", "Rediscover", "Forgotten favorites", "Most played", "Smart playlists", "Listening stats")

internal fun collection(items: List<Item>, name: String, key: String = "", history: Boolean = true): List<Item> = when (name) {
    "Recommended songs" -> devicePicks(items, history)
    "Songs" -> items.filterNot(Item::video)
    "Downloads" -> items.filter { it.downloaded }
    "Music videos" -> items.filter(Item::musicVideo)
    "Videos" -> items.filter(Item::video)
    "Albums" -> items.filter { it.album == key }.sortedBy { it.media.track }
    "Artists" -> items.filter { it.artist == key }
    "Genres" -> items.filter { it.media.genre.ifEmpty { "Unclassified" } == key }
    "Folders" -> items.filter { it.media.folder == key }
    "Favorites" -> items.filter { it.mark.favorite }
    "History", "Recently played" -> items.filter { it.mark.lastPlayed > 0 }.sortedByDescending { it.mark.lastPlayed }
    "Most played" -> items.filter { it.mark.plays > 0 }.sortedByDescending { it.mark.plays }
    "In rotation" -> {
        val artists = items.filter { it.mark.favorite || it.mark.plays > 0 }.groupingBy(Item::artist)
            .eachCount().entries.sortedByDescending { it.value }.take(5).map { it.key }.toSet()
        if (artists.isEmpty()) emptyList() else items.filter { it.artist in artists }
            .sortedBy { it.mark.lastPlayed }.take(50)
    }
    "Rediscover" -> items.filter { it.mark.lastPlayed in 1 until System.currentTimeMillis() - 604_800_000L }
        .sortedBy { it.mark.lastPlayed }
    "Forgotten favorites" -> forgottenFavorites(items)
    "Unplayed" -> items.filter { it.mark.lastPlayed == 0L }
    "Long listens" -> items.filter { it.duration >= 600_000 }
    "Daily mix" -> dailyMix(items)
    else -> items
}

@Composable
internal fun DisconnectedDrive() {
    val model = ui
    Empty("Drive disconnected", "Reconnect your drive to see its recordings. Your playlists are saved.",
        "Manage library") { model.go(Page.Storage) }
}

@Composable
fun Home(twoColumns: Boolean) {
    val model = ui
    val items = model.library.items
    val stored = if (model.options[Pref.remember]) model.dao.positionsRemembered().value else emptyMap()
    val available = model.options[Pref.homeHidden]
    val history = model.options[Pref.history]
    val sections by produceState<Map<String, List<Item>>>(emptyMap(), items, available, history) {
        value = withContext(Dispatchers.Default) {
            val sections = homeSections.dropLast(2).filterNot(available::contains)
                .filter { history || it !in setOf("In rotation", "Forgotten favorites", "Rediscover", "Recently played", "Most played") }
                .associateWith { collection(items, it, history = history).take(10) }.toMutableMap()
            // Keep adjacent shelves distinct. The full Rediscover view still includes every match.
            val favorites = sections["Forgotten favorites"].orEmpty()
            if (favorites.isNotEmpty() && "Rediscover" in sections) {
                sections["Rediscover"] = sections.getValue("Rediscover").filterNot { it in favorites }
            }
            sections
        }
    }
    val splitFeature = twoColumns && "Recently added" !in available
    val shelves = sections.entries.filter { it.value.isNotEmpty() && (!splitFeature || it.key != "Recently added") }
    val current = model.current
    val feature = current ?: sections["Recently played"]?.firstOrNull() ?: items.firstOrNull()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item("masthead") {
            Row(Modifier.fillMaxWidth().padding(start = edge, end = 8.dp).height(76.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Wordmark(102.dp)
                Spacer(Modifier.weight(1f))
                if (model.options[Pref.online]) Action(R.drawable.ic_radio, "Online music") {
                    model.go(Page.Online)
                }
                Action(R.drawable.ic_history, "History") { model.go(Page.Collection, "History") }
                Action(R.drawable.ic_settings, "Settings") { model.go(Page.Settings) }
            }
        }
        if (items.isNotEmpty() || model.options[Pref.online]) item("mixes") {
            ScrollPills {
                if (items.isNotEmpty()) Pill("Made for You", false, R.drawable.ic_wave, compact = true) {
                    model.go(Page.Daily)
                }
                if (model.options[Pref.online]) Pill("Discover", false, R.drawable.ic_globe, compact = true) {
                    model.discover.open(model.options[Pref.languages])
                    model.go(Page.Discover)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        model.scan.problem?.let { problem ->
            item("problem") { RowAction("Library access", R.drawable.ic_info, problem) { model.go(Page.Storage) } }
        }
        if (items.isEmpty()) {
            if (!model.scan.busy && model.library.ready) item("empty") {
                if (model.scan.offlineTrees.isNotEmpty()) DisconnectedDrive()
                else StartListening(current, stored)
            }
        } else {
            if (feature != null) item("feature") {
                if (splitFeature) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            Featured(feature, stored[feature.uri] ?: 0L, current != null, items, paired = true)
                        }
                        Column(Modifier.weight(1f)) {
                            Added(items, 3)
                        }
                    }
                } else Featured(feature, stored[feature.uri] ?: 0L, current != null, items)
                Spacer(Modifier.height(12.dp))
            }
            for (pair in shelves.chunked(if (twoColumns) 2 else 1)) {
                item("shelf" + pair.first().key) {
                    Row(Modifier.fillMaxWidth()) {
                        for ((name, rows) in pair) Column(Modifier.weight(1f)) {
                            if (name == "Recently added") Added(items, 4)
                            else {
                                Section(name) { model.go(Page.Collection, name) }
                                LazyRow(contentPadding = PaddingValues(horizontal = edge),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    itemsIndexed(rows, key = { _, item -> item.uri }) { i, item ->
                                        Tile(item, Modifier.width(if (item.video) 204.dp else 146.dp), wide = item.video,
                                            onLong = { model.track(item) }) { model.play(rows, i) }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            if ("Smart playlists" !in available) item("smart") {
                Section("Smart playlists")
                LazyRow(contentPadding = PaddingValues(horizontal = edge),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Daily mix", "Unplayed", "Long listens")) { name ->
                        Pill(name, false, R.drawable.ic_wave) { model.go(Page.Collection, name) }
                    }
                }
            }
            if ("Listening stats" !in available) item("stats") {
                Spacer(Modifier.height(16.dp))
                val (videos, length) = remember(items) { items.count(Item::video) to items.sumOf(Item::duration) / 60_000 }
                val stats = quantity(R.plurals.songs, items.size - videos) + " · " + quantity(R.plurals.videos, videos) +
                    " · " + if (length >= 60) (length / 60).toString() + " hr of media" else "$length min of media"
                RowAction("Listening stats", R.drawable.ic_stats, stats) { model.go(Page.Stats) }
            }
        }
    }
}

@Composable
private fun StartListening(current: Item?, stored: Map<String, Long>) {
    val model = ui
    if (current?.online == true) {
        Featured(current, stored[current.uri] ?: 0L, true, listOf(current))
        RowAction("Online music", R.drawable.ic_radio, "Search, play and download songs") { model.go(Page.Online) }
    } else Box(Modifier.widthIn(max = 640.dp).padding(horizontal = edge, vertical = 8.dp)) {
        RadioGraphic("Find your next song", "Search online") { model.go(Page.Online) }
    }
    RowAction("Manage library", R.drawable.ic_folder,
        if (model.access.any) "No matching files yet. Try another folder or adjust your library filters."
        else "Listen offline with your own music and videos. Share a folder or allow media access.") {
        model.go(Page.Storage)
    }
    if (model.options[Pref.online] && model.library.streams.isNotEmpty()) {
        val saved = model.library.streams.filter { it.mark.favorite }.take(5)
        if (saved.isNotEmpty()) {
            Section("Online favorites") { model.go(Page.Online) }
            saved.forEachIndexed { i, track -> TrackRow(track) { model.play(saved, i) } }
        }
    }
    if (model.options[Pref.history] && "Listening stats" !in model.options[Pref.homeHidden] &&
        (model.library.streams.isNotEmpty() || current != null || model.options[Pref.dailyReplay])) {
        RowAction("Listening stats", R.drawable.ic_stats) { model.go(Page.Stats) }
    }
}

@Composable
private fun Added(items: List<Item>, limit: Int) {
    val model = ui
    Section("Recently added") { model.go(Page.Collection, "Recently added") }
    items.take(limit).forEachIndexed { index, item -> TrackRow(item) { model.play(items, index) } }
}

@Composable
private fun LibraryDao.positionsRemembered(): State<Map<String, Long>> {
    val source = remember(this) { positions() }
    val rows by source.collectAsStateWithLifecycle(emptyList())
    return rememberUpdatedState(remember(rows) { rows.associate { it.uri to it.position } })
}

@Composable
private fun Featured(item: Item, position: Long, active: Boolean, items: List<Item>, paired: Boolean = false) {
    val model = ui
    val art = rememberArt(item, 640)
    val tint = art.tint ?: Ember
    val showPause = active && model.state.showPause
    val title = when {
        active && model.state.waitingForFocus -> "Paused during interruption"
        active && model.state.playing -> "Now playing"
        active || position > 0 || item.mark.lastPlayed > 0 -> "Continue listening"
        else -> "From your library"
    }
    BoxWithConstraints(Modifier.padding(horizontal = edge).fillMaxWidth()
        .clip(RoundedCornerShape(24.dp)).background(MediaColors.featureBase)
        .combinedClickable(onLongClick = { model.track(item) }, onClick = {
            if (active) model.go(Page.Player) else model.play(items, items.indexOf(item), start = position)
        })) {
        val narrow = maxWidth < 340.dp
        val width = minOf(maxWidth * .44f, 208.dp)
        val height = maxOf(if (paired) 244.dp else 196.dp, width + 40.dp)
        Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(
            tint.copy(alpha = .18f), MediaColors.featureTint(tint)))))
        if (maxWidth < 310.dp || largeText && maxWidth < 480.dp) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Cover(item, Modifier.size(78.dp), radius = 10.dp, art = art)
                    Column(Modifier.weight(1f)) {
                        Line(title, style = type.bodySmall, color = Paper, max = 2)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PlayButton(showPause, 48.dp, active && model.state.loading, Paper, Ink) {
                                if (active) model.engine?.toggle()
                                else model.play(items, items.indexOf(item), start = position, expand = false)
                            }
                            if (!item.needsDetails) Line(formatTime(item.duration), style = type.labelMedium, color = Paper)
                        }
                    }
                }
                Line(item.title, style = type.titleLarge, color = Paper, max = 2)
                Line(item.credit, style = type.bodyMedium, color = Paper)
            }
            return@BoxWithConstraints
        }
        Box(Modifier.align(Alignment.CenterEnd).padding(end = if (narrow) 12.dp else 20.dp).size(width)) {
            Canvas(Modifier.fillMaxSize().offset(x = width * .28f)) {
                val r = size.minDimension / 2f
                drawCircle(Color(0xff121110), r)
                for (index in 0..18) drawCircle(Color.White.copy(alpha = .105f),
                    r * (.45f + index * .029f), style = Stroke(1f))
                drawCircle(Ember, r * .35f)
            }
            Cover(item, Modifier.fillMaxSize(), radius = 12.dp, art = art)
        }
        Column(Modifier.width(maxWidth - width - if (narrow) 16.dp else 32.dp).heightIn(min = height)
            .padding(start = if (narrow) 14.dp else 20.dp, top = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween) {
            Line(title, style = type.bodySmall, color = Paper.copy(alpha = .84f), max = 2)
            Column(Modifier.padding(vertical = 12.dp)) {
                Line(item.title, Modifier.fillMaxWidth(), style = if (narrow) type.titleLarge else type.headlineSmall, color = Paper, max = 2)
                Line(item.credit, style = type.bodyMedium, color = MediaColors.featureCredit)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PlayButton(showPause, 48.dp, active && model.state.loading, Paper, Ink) {
                    if (active) model.engine?.toggle() else model.play(items, items.indexOf(item), start = position, expand = false)
                }
                Line(formatTime(item.duration), style = type.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = Paper.copy(alpha = .84f))
            }
        }
    }
}

@Composable
fun TrackRow(
    item: Item, selected: Boolean = false, selecting: Boolean = false, subtitle: String = item.credit,
    long: (() -> Unit)? = null, tail: (@Composable () -> Unit)? = null, art: Art? = null, click: () -> Unit,
) {
    val model = ui
    // A position tick should not recompose every visible row or the open track menu.
    val playback by remember(model, item.uri) {
        derivedStateOf { model.state.let { state -> state.playing.takeIf { state.current?.uri == item.uri } } }
    }
    Row(Modifier.fillMaxWidth().background(if (selected) colors.primaryContainer else Color.Transparent)
        .semantics { if (selecting) this.selected = selected }
        .combinedClickable(onLongClickLabel = if (long != null) "Select" else "Track options",
            onLongClick = long ?: { model.track(item) }, onClick = click)
        .padding(start = edge, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            Cover(item, Modifier.size(52.dp), 8.dp, art = art)
            if (selected || playback == true || item.video) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .42f)),
                    contentAlignment = Alignment.Center) {
                    Glyph(when {
                        selected -> R.drawable.ic_tick
                        playback == true -> R.drawable.ic_eq
                        else -> R.drawable.ic_video
                    }, if (selected) "Selected" else if (item.video) "Video" else "Playing", 20.dp, Paper)
                }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
            Line(item.title, color = if (playback != null) colors.primary else colors.onSurface, max = if (largeText) 2 else 1)
            Small(subtitle)
        }
        if (tail != null) tail()
        else if (selecting) Checkbox(selected, null, Modifier.padding(end = 16.dp))
        else {
            if (item.mark.favorite) {
                Glyph(R.drawable.ic_liked, "Favorite", 14.dp, colors.primary)
                Spacer(Modifier.width(8.dp))
            }
            if (!largeText && !item.needsDetails) Line(formatTime(item.duration), style = type.bodySmall.copy(fontFeatureSettings = "tnum"), color = colors.onSurfaceVariant)
            Action(R.drawable.ic_more, "Options for " + item.title, size = 20.dp) { model.track(item) }
        }
    }
}

@Composable
fun Tile(
    item: Item?, modifier: Modifier, title: String = item?.title.orEmpty(), subtitle: String = item?.credit.orEmpty(),
    wide: Boolean = false, custom: String? = null, fallback: Int = R.drawable.album_sleeve, selected: Boolean = false,
    artist: Boolean = false, onLong: (() -> Unit)? = null, click: () -> Unit,
) {
    // Round the press effect over the cover. The artist line needs both bottom corners.
    Column(modifier.clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
        .combinedClickable(onLongClick = onLong, onClick = click)) {
        Box {
            Cover(item, Modifier.fillMaxWidth().aspectRatio(if (wide) 16/9f else 1f)
                .then(if (artist) Modifier.clip(CircleShape) else Modifier), 12.dp, 384, custom, fallback)
            if (selected || item?.video == true) {
                Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(32.dp).background(
                    if (selected) colors.primary else Ink.copy(alpha = .75f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Glyph(if (selected) R.drawable.ic_tick else R.drawable.ic_video,
                        if (selected) "Selected" else "Video", 18.dp, if (selected) colors.onPrimary else Paper)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Line(title, style = type.titleSmall)
        Line(subtitle, style = type.bodySmall, color = colors.onSurfaceVariant)
    }
}
