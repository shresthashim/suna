package com.suna.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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

@Composable
fun OnlineScreen() {
    val model = ui
    val enabled = model.options[Pref.online]
    val search = model.online
    DisposableEffect(search) { onDispose { search.cancel() } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Header("Online music", model::back) {
            Action(R.drawable.ic_lock, "Privacy settings") { model.go(Page.Data) }
        }
        if (!enabled) {
            LazyColumn(Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = edge, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                item { RadioGraphic() }
                item { Text("Beyond your library", style = type.headlineMedium) }
                item {
                    Text("Search Audius and stream full songs in Suna, even when they aren’t on your phone. No account required.",
                        style = type.bodyLarge)
                }
                item {
                    Text("Online searches go to Audius. Playing music and loading covers use data from Audius and its media hosts. Device searches and local files stay private.",
                        style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
                item {
                    Button({ model.set(Pref.online, true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                        Glyph(R.drawable.ic_radio, size = 22.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Enable online music", style = type.titleMedium)
                    }
                    TextButton(model::back, Modifier.fillMaxWidth()) { Text("Keep listening offline") }
                }
            }
            return@Column
        }
        val focus = LocalFocusManager.current
        val state = rememberLazyListState()
        val hasQuery = search.query.isNotBlank()
        fun submit() {
            focus.clearFocus()
            if (hasQuery) search.search()
        }
        LaunchedEffect(search.submitted, search.query) { state.scrollToItem(0) }
        LazyColumn(Modifier.widthIn(max = 800.dp).fillMaxSize(), state,
            contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                OutlinedTextField(search.query, search::edit,
                    Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 6.dp),
                    label = { Text("Search Audius") },
                    placeholder = { Text("Song or artist") },
                    trailingIcon = {
                        Row {
                            if (search.query.isNotEmpty()) Action(R.drawable.ic_close, "Clear online search") { search.edit("") }
                            Action(R.drawable.ic_search, "Search online", active = hasQuery, enabled = hasQuery) { submit() }
                        }
                    },
                    singleLine = true, shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onSearch = { submit() }))
            }
            if (hasQuery) item {
                OpenYouTubeMusic(search.query)
            }
            if (search.loading) {
                item { LinearProgressIndicator(Modifier.padding(horizontal = edge, vertical = 12.dp).fillMaxWidth()) }
                item { Small("Searching Audius…", Modifier.padding(horizontal = edge)) }
            } else if (search.error != null) {
                item {
                    RowAction("Try again", R.drawable.ic_refresh, search.error) { search.search() }
                }
            } else if (search.submitted != null) {
                if (search.results.isEmpty()) item {
                    RowAction("No streamable songs", R.drawable.ic_music, "Try another title or artist on Audius.")
                } else {
                    item { Section(if (search.submitted == "") "Trending on Audius" else "Songs on Audius") }
                    items(search.results, key = { it.item.uri }) { result ->
                        val track = model.library.byId[result.item.uri] ?: result.item
                        val cover by produceState<Art?>(null, result.item.uri, result.cover) {
                            value = Artwork.onlineCover(model.app, result)
                        }
                        TrackRow(track, art = cover) { model.play(listOf(track)) }
                    }
                }
                item {
                    TextButton({ search.edit("") }, Modifier.padding(horizontal = edge)) { Text("Back to online library") }
                }
            } else if (!hasQuery) {
                item {
                    Box(Modifier.padding(horizontal = edge, vertical = 12.dp)) {
                        RadioGraphic {
                            focus.clearFocus()
                            search.search("")
                        }
                    }
                }
                val saved = model.library.streams.filter { it.mark.favorite }.sortedBy { it.title.lowercase() }
                if (saved.isNotEmpty()) {
                    item { Section("Online favorites") }
                    itemsIndexed(saved, key = { _, track -> "saved" + track.uri }) { index, track ->
                        TrackRow(track) { model.play(saved, index) }
                    }
                }
                if (model.options[Pref.history]) {
                    val recent = model.library.streams.filter { it.mark.lastPlayed > 0 }
                        .sortedByDescending { it.mark.lastPlayed }.take(12)
                    if (recent.isNotEmpty()) {
                        item { Section("Recently streamed") }
                        itemsIndexed(recent, key = { _, track -> "recent" + track.uri }) { index, track ->
                            TrackRow(track) { model.play(recent, index) }
                        }
                    }
                }
                if (saved.isEmpty()) item {
                    RowAction("Online favorites", R.drawable.ic_heart, "Tap the heart on a stream to find it here. Playing it again uses data.")
                }
            } else item {
                RowAction("Search Audius", R.drawable.ic_radio, "Play available tracks inside Suna") { submit() }
            }
        }
    }
}

@Composable
private fun RadioGraphic(trending: (() -> Unit)? = null) {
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
                Text("Trending this week", style = type.titleLarge)
                Button(trending) { Text("Explore Audius") }
            }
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
