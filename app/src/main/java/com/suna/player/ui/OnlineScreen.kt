package com.suna.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.Canvas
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
fun OnlineScreen() {
    val model = ui
    val search = model.online
    DisposableEffect(search) { onDispose { search.cancel() } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Header("Online music", model::back) {
            Action(R.drawable.ic_lock, "Privacy settings") { model.go(Page.Data) }
        }
        if (!model.options[Pref.online]) {
            OnlineWelcome()
            return@Column
        }
        val focus = LocalFocusManager.current
        val state = rememberLazyListState()
        val typed = search.query.isNotBlank()
        val request = search.request
        fun submit() {
            focus.clearFocus()
            if (typed) search.submit()
        }
        LaunchedEffect(request, search.query) { state.scrollToItem(0) }
        LazyColumn(Modifier.widthIn(max = 800.dp).fillMaxSize(), state,
            contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                OutlinedTextField(search.query, search::edit,
                    Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 6.dp),
                    label = { Text("Search Audius") },
                    placeholder = { Text("Artist, title or link") },
                    trailingIcon = {
                        Row {
                            if (search.query.isNotEmpty()) Action(R.drawable.ic_close, "Clear online search") { search.reset() }
                            Action(R.drawable.ic_search, "Search online", active = typed, enabled = typed) { submit() }
                        }
                    },
                    singleLine = true, shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onSearch = { submit() }))
            }
            if (request == null || request is Discovery.Search) item {
                ScrollPills {
                    Scope.entries.forEach { category ->
                        Pill(category.label, category == search.category) {
                            focus.clearFocus()
                            search.change(category)
                        }
                    }
                }
            }
            when {
                request != null -> onlineResults(model, request)
                search.error != null -> item { RowAction("Check your search", R.drawable.ic_info, search.error) }
                typed -> item {
                    RowAction(if (sharedPath(search.query) == null) "Search Audius" else "Open Audius link",
                        R.drawable.ic_radio, "Play available songs inside Suna") { submit() }
                }
                search.category == Scope.Songs -> onlineLibrary(model) { focus.clearFocus() }
                search.category == Scope.Playlists -> item {
                    RowAction("Discover playlists", R.drawable.ic_lists,
                        "Search by name or paste a public Audius playlist or album link. Review songs before saving.")
                }
                else -> item {
                    RowAction("Downloads", R.drawable.ic_download,
                        "Search for full tracks that artists have made available to download without signing in.")
                }
            }
            if (typed && !search.query.contains("://") && search.query.length <= 120) item {
                OpenYouTubeMusic(search.query)
            }
            if (request != null) item {
                TextButton(search::reset, Modifier.padding(horizontal = edge)) { Text("Back to online library") }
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
            Text("Search Audius, stream full songs and explore public playlists. No account required.",
                style = type.bodyLarge)
        }
        item {
            Text("Online searches go to Audius. Music, artwork and downloads use data from Audius and its media hosts. Device searches and local files stay private.",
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

@Composable
internal fun ProviderLinks(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val model = ui
    fun open(path: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, "https://audius.co/documents/$path.pdf".toUri()))
        } catch (_: ActivityNotFoundException) {
            model.catalog.report("Install a browser to open this document.")
        } catch (_: SecurityException) {
            model.catalog.report("This device can’t open the document.")
        }
    }
    FlowRow(modifier) {
        TextButton({ open("PrivacyPolicy") }) { Text("Audius privacy policy") }
        TextButton({ open("ApiTerms") }) { Text("API terms") }
    }
}

private fun LazyListScope.onlineLibrary(model: Model, clearFocus: () -> Unit) {
    val search = model.online
    item {
        Box(Modifier.padding(horizontal = edge, vertical = 8.dp)) {
            RadioGraphic {
                clearFocus()
                search.open(Discovery.Trending())
            }
        }
    }
    item {
        ScrollPills {
            genres.forEach { genre ->
                Pill(genre, false) {
                    clearFocus()
                    search.open(Discovery.Trending(genre))
                }
            }
        }
    }
    val streams = model.library.streams
    val saved = streams.filter { it.mark.favorite }.sortedBy { it.title.lowercase() }
    val recent = if (model.options[Pref.history]) streams.filter { it.mark.lastPlayed > 0 }
        .sortedByDescending { it.mark.lastPlayed }.take(12) else emptyList()
    val chosen = model.entries.values.flatten().mapTo(hashSetOf(), Entry::uri)
    model.state.queue.filter(Item::online).mapTo(chosen, Item::uri)
    val missing = (saved + recent + streams.filter { it.uri in chosen }).distinctBy(Item::uri).filter(Item::needsDetails)
    if (missing.isNotEmpty()) item {
        if (search.refreshing) LinearProgressIndicator(Modifier.padding(edge).fillMaxWidth())
        else RowAction("Refresh saved titles", R.drawable.ic_refresh,
            "Look up " + minOf(missing.size, MIX_LIMIT) + " saved track IDs on Audius for this session.") {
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
    if (saved.isEmpty()) item {
        RowAction("Online favorites", R.drawable.ic_heart,
            "Tap the heart on a stream to find it here. Playing it again uses data.")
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
internal fun ShareSongLink(url: String, close: () -> Unit) {
    val context = LocalContext.current
    val model = ui
    RowAction("Share song link", R.drawable.ic_share, "Public Audius page") {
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

@Composable
private fun OpenYouTubeMusic(query: String) {
    val context = LocalContext.current
    val model = ui
    RowAction("Search YouTube Music", R.drawable.ic_external, "Opens the app or your browser") {
        if (!model.app.onlineEnabled || query.isBlank()) return@RowAction
        val target = Uri.Builder().scheme("https").authority("music.youtube.com").path("/search")
            .appendQueryParameter("q", query.trim()).build()
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, target))
        } catch (_: ActivityNotFoundException) {
            model.catalog.report("Install a browser or YouTube Music to open this search.")
        } catch (_: SecurityException) {
            model.catalog.report("This device can’t open YouTube Music.")
        }
    }
}
