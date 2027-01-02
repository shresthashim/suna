package com.suna.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.Context
import androidx.core.net.toUri
import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.suna.player.online.*

@Composable
internal fun OnlineScreen(
    search: OnlineSearch = ui.online, download: OnlineDownload = ui.download, feed: DiscoverFeed = ui.discover,
) {
    val model = ui
    DisposableEffect(search) { onDispose { search.cancel() } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!model.options[Pref.online]) {
            Header("Online music", model::back) {
                Action(R.drawable.ic_lock, "Privacy settings") { model.go(Page.Data) }
            }
            OnlineWelcome()
            return@Column
        }
        val provider = search.provider
        val focus = LocalFocusManager.current
        Row(Modifier.widthIn(max = 800.dp).fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Action(R.drawable.ic_back, "Back", click = model::back)
            ProviderPicker(provider, Modifier.weight(1f)) {
                focus.clearFocus()
                search.select(it)
            }
            DownloadShortcut(model)
            if (search.request is Discovery.Search) {
                Action(R.drawable.ic_refresh, "Refresh search results", enabled = !search.loading) {
                    search.load(refresh = true)
                }
            } else Action(R.drawable.ic_lock, "Privacy settings") { model.go(Page.Data) }
        }
        // Keep each result list's place in memory only, alongside its loaded pages.
        val position = search.position
        val state = remember(position) { LazyListState(position.index, position.offset) }
        DisposableEffect(state) {
            onDispose {
                position.index = state.firstVisibleItemIndex
                position.offset = state.firstVisibleItemScrollOffset
            }
        }
        val typed = search.query.isNotBlank()
        val request = search.request
        val library = if (!typed && request == null && search.category == Scope.Songs)
            rememberOnlineLibrary(model, provider) else null
        fun submit() {
            focus.clearFocus()
            if (typed) search.submit()
        }
        LazyColumn(Modifier.widthIn(max = 800.dp).fillMaxSize(), state,
            contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                OutlinedTextField(search.query, search::edit,
                    Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 6.dp),
                    label = { Text("Search ${provider.label}") },
                    placeholder = { Text("Artist, title or link") },
                    trailingIcon = {
                        Row {
                            if (search.query.isNotEmpty()) Action(R.drawable.ic_close, "Clear online search", click = search::clearSearch)
                            Action(R.drawable.ic_search, "Search online", active = typed, enabled = typed) { submit() }
                        }
                    },
                    singleLine = true, shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onSearch = { submit() }))
            }
            if (request == null || request is Discovery.Search) item {
                ScrollPills {
                    provider.categories.forEach { category ->
                        Pill(category.label, category == search.category, compact = true) {
                            focus.clearFocus()
                            search.change(category)
                        }
                    }
                }
            }
            when {
                request != null -> onlineResults(model, search, request, download)
                search.error != null -> item { RowAction("Check your search", R.drawable.ic_info, search.error) }
                typed -> item {
                    val prompt = when {
                        musicLink(search.query) != null -> "Open YouTube Music link"
                        sharedPath(search.query) != null -> "Open Audius link"
                        else -> "Search " + provider.label
                    }
                    RowAction(prompt,
                        R.drawable.ic_radio, "Play available songs inside Suna") { submit() }
                }
                library != null -> onlineLibrary(model, search, feed, library) { focus.clearFocus() }
                search.category == Scope.Playlists -> item {
                    RowAction("Discover playlists", R.drawable.ic_lists,
                        "Search by name or paste a public playlist link. Review songs before saving.")
                }
                search.category == Scope.Artists -> item {
                    RowAction("Find an artist", R.drawable.ic_music, "Search for a name and open their top songs.")
                }
                search.category == Scope.Albums -> item {
                    RowAction("Find an album", R.drawable.ic_library, "Search for an album or single by name.")
                }
                search.category == Scope.Videos -> item {
                    RowAction("Listen to a video", R.drawable.ic_radio,
                        "Search music videos, live sessions and performances to play their audio.")
                }
                else -> item {
                    RowAction("Downloads", R.drawable.ic_download,
                        "Search for full tracks that artists have made available to download without signing in.")
                }
            }
            if (request != null) item {
                TextButton(search::reset, Modifier.padding(horizontal = edge)) { Text("Back to online library") }
            }
        }
    }
}

@Composable
private fun DownloadShortcut(model: Model) {
    val entries = model.app.downloads.entries.collectAsStateWithLifecycle()
    val count by remember { derivedStateOf { entries.value.count { !it.finished } } }
    Box {
        Action(R.drawable.ic_download, "Download manager",
            Modifier.semantics { if (count > 0) stateDescription = "$count pending" }) { model.go(Page.Transfers) }
        if (count > 0) Badge(Modifier.align(Alignment.TopEnd), containerColor = colors.primary,
            contentColor = colors.onPrimary) { Text(count.toString()) }
    }
}

@Composable
private fun ProviderPicker(current: Provider, modifier: Modifier, select: (Provider) -> Unit) {
    Row(modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        .clip(RoundedCornerShape(18.dp)).background(colors.surfaceContainerHigh)
        .selectableGroup().padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Provider.entries.forEach { source ->
            val selected = source == current
            val fill by animateColorAsState(if (selected) colors.primary else colors.surfaceContainerHigh,
                label = "Music provider")
            Box(Modifier.weight(if (source == Provider.YouTube) 1.3f else 1f)
                .clip(RoundedCornerShape(15.dp)).background(fill)
                .selectable(selected, role = Role.Tab) { select(source) }
                .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center) {
                Text(source.label, style = type.titleSmall, textAlign = TextAlign.Center,
                    color = if (selected) colors.onPrimary else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun ScrollPills(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = edge),
        horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun OnlineWelcome() {
    val model = ui
    LazyColumn(Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = edge, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { RadioGraphic() }
        item { Text("Beyond your library", style = type.headlineMedium) }
        item {
            Text("Search YouTube Music and Audius, play public songs and mix them with your library. Suna needs no account.",
                style = type.bodyLarge)
        }
        item {
            Text("Your selected service receives online searches and media requests. Local files and device searches stay private. You can open songs in YouTube Music if sign-in is required.",
                style = type.bodyMedium, color = colors.onSurfaceVariant)
        }
        item { ProviderLinks() }
        item {
            Button({ model.set(Pref.online, true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Glyph(R.drawable.ic_radio, size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Text("Enable online music", style = type.titleMedium)
            }
            TextButton(model::back, Modifier.fillMaxWidth()) { Text("Keep listening offline") }
        }
    }
}

private fun Model.openExternal(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        catalog.report("Install a browser to open this link.")
    } catch (_: SecurityException) {
        catalog.report("This device can’t open the link.")
    }
}

internal fun Model.openLatestRelease(context: Context) {
    openExternal(context, "https://github.com/shresthashim/suna/releases/latest")
}

internal fun Model.openSong(context: Context, item: Item) {
    if (options[Pref.online] && item.online) musicUrl(item.uri)?.let { openExternal(context, it) }
}

internal fun Model.tryAudius(item: Item) {
    if (!options[Pref.online] || !item.online || item.provider != Provider.YouTube) return
    go(Page.Online)
    if (item.needsDetails) {
        online.reset()
        online.select(Provider.Audius)
    } else {
        val term = (item.media.title + " " + item.media.artist).take(120).trim()
        online.open(Discovery.Search(term, Scope.Songs, Provider.Audius))
    }
}

@Composable
internal fun ProviderLinks(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val model = ui
    fun open(url: String) = model.openExternal(context, url)
    FlowRow(modifier) {
        TextButton({ open("https://www.youtube.com/t/terms") }) { Text("YouTube terms") }
        TextButton({ open("https://policies.google.com/privacy") }) { Text("Google privacy") }
        TextButton({ open("https://audius.co/documents/PrivacyPolicy.pdf") }) { Text("Audius privacy") }
        TextButton({ open("https://audius.co/documents/ApiTerms.pdf") }) { Text("Audius terms") }
    }
}

private data class OnlineLibrary(
    val saved: List<Item> = emptyList(),
    val recent: List<Item> = emptyList(),
    val missing: List<Item> = emptyList(),
)

/** Keep large playlist joins off the frame that lays out the search field and first rows. */
@Composable
private fun rememberOnlineLibrary(model: Model, provider: Provider): OnlineLibrary {
    val all = model.library.streams
    val entries = model.entries
    val queue = model.state.queue
    val history = model.options[Pref.history]
    val shelf by key(provider, history) {
        produceState(OnlineLibrary(), all, entries, queue) {
            value = withContext(Dispatchers.Default) {
                val streams = all.filter { it.provider == provider }
                val saved = streams.filter { it.mark.favorite }.sortedBy { it.title.lowercase() }
                val recent = if (history) streams.filter { it.mark.lastPlayed > 0 }
                    .sortedByDescending { it.mark.lastPlayed }.take(12) else emptyList()
                val unresolved = streams.filter(Item::needsDetails)
                val missing = if (unresolved.isEmpty()) emptyList() else {
                    val requested = unresolved.mapTo(hashSetOf(), Item::uri)
                    val chosen = queue.mapTo(hashSetOf(), Item::uri)
                    entries.values.forEach { list ->
                        list.forEach { if (it.uri in requested) chosen.add(it.uri) }
                    }
                    (saved + recent + unresolved.filter { it.uri in chosen }).filter(Item::needsDetails)
                        .distinctBy(Item::uri)
                }
                OnlineLibrary(saved, recent, missing)
            }
        }
    }
    return shelf
}

private fun LazyListScope.onlineLibrary(
    model: Model, search: OnlineSearch, feed: DiscoverFeed, library: OnlineLibrary, clearFocus: () -> Unit,
) {
    if (search.provider == Provider.YouTube) item {
        DiscoverCard {
            clearFocus()
            feed.open(model.options[Pref.languages])
            model.go(Page.Discover)
        }
    }
    item {
        ScrollPills {
            val youtube = search.provider == Provider.YouTube
            Pill("Made for You", false, R.drawable.ic_wave, compact = true) {
                clearFocus()
                model.go(Page.Daily, key = search.provider.name)
            }
            Pill(if (youtube) "Global top 100" else "Trending", false, R.drawable.ic_radio, compact = true) {
                clearFocus()
                search.open(Discovery.Trending(provider = search.provider))
            }
            val choices = if (youtube) listOf("Today", "This week") else genres
            choices.forEach { genre ->
                Pill(genre, false, compact = true) {
                    clearFocus()
                    search.open(Discovery.Trending(genre, search.provider))
                }
            }
        }
    }
    val (saved, recent, missing) = library
    if (missing.isNotEmpty()) item {
        if (search.refreshing) LinearProgressIndicator(Modifier.padding(edge).fillMaxWidth())
        else RowAction("Refresh saved titles", R.drawable.ic_refresh,
            "Look up " + minOf(missing.size, MIX_LIMIT) + " saved IDs with their original services for this session.") {
            search.refresh(missing)
        }
    }
    if (saved.isNotEmpty()) {
        item { Section("Online favorites") }
        itemsIndexed(saved, key = { _, track -> "saved" + track.uri }) { index, track ->
            TrackRow(track) { model.play(saved, index) }
        }
    }
    if (recent.isNotEmpty()) {
        item { Section("Recently streamed") }
        itemsIndexed(recent, key = { _, track -> "recent" + track.uri }) { index, track ->
            TrackRow(track) { model.play(recent, index) }
        }
    }
    if (saved.isEmpty() && recent.isEmpty()) item {
        RowAction("Online favorites", R.drawable.ic_heart,
            "Tap the heart on a song to keep it here.")
    }
}

@Composable
internal fun RadioGraphic(
    title: String = "Trending this week", action: String = "Explore Audius", trending: (() -> Unit)? = null,
) {
    val accent = colors.primary
    val base = colors.surfaceContainer
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.horizontalGradient(listOf(base, colors.primaryContainer)))) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .84f, size.height * .40f)
            repeat(9) { n ->
                drawCircle(accent.copy(alpha = .32f), (n * 14 + 25).dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
            }
            drawCircle(accent, 17.dp.toPx(), center)
            drawCircle(base, 4.dp.toPx(), center)
        }
        Column(Modifier.padding(22.dp).fillMaxWidth(.73f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(R.drawable.ic_radio, size = 32.dp, tint = accent)
            if (trending == null) Text("suna.", style = type.displaySmall)
            else {
                Text(title, style = type.titleLarge)
                Button(trending) { Text(action) }
            }
        }
    }
}

@Composable
internal fun ShareSongLink(url: String, provider: Provider, close: () -> Unit) {
    val context = LocalContext.current
    val model = ui
    RowAction("Share song link", R.drawable.ic_share, "Public ${provider.label} page") {
        if (!model.app.onlineEnabled) return@RowAction
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        close()
        try {
            context.startActivity(Intent.createChooser(share, "Share song link"))
        } catch (_: ActivityNotFoundException) {
            model.catalog.report("No app is available to share this link.")
        } catch (_: SecurityException) {
            model.catalog.report("This device can’t share the link.")
        }
    }
}
