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
import com.suna.player.online.*

internal fun LazyListScope.onlineResults(
    model: Model, search: OnlineSearch, request: Discovery, download: OnlineDownload,
) {
    val page = search.page
    val source = request.provider.label
    val mix = page.selected
    val tracks = page.songs.map { result ->
        val saved = model.library.byId[result.item.uri]
        if (saved == null) result.item else Item(result.item.media, saved.mark)
    }
    val empty = page.lists.isEmpty() && tracks.isEmpty()
    val lists = request is Discovery.Search && request.scope in listOf(Scope.Playlists, Scope.Artists, Scope.Albums)
    val downloads = request is Discovery.Search && request.scope == Scope.Downloads
    val selection = request !is Discovery.Search && !(request is Discovery.Shared && mix == null)
    val heading = when (request) {
        is Discovery.Artist -> request.name
        is Discovery.Related -> request.name + " radio"
        is Discovery.Trending -> mix?.name ?: request.genre?.let { "Trending in $it" } ?: "Trending on $source"
        is Discovery.Set, is Discovery.Shared -> mix?.name ?: "Shared song"
        is Discovery.Search -> when (request.scope) {
            Scope.Songs -> "Songs on $source"
            Scope.Artists -> "Artists on $source"
            Scope.Albums -> "Albums and singles"
            Scope.Videos -> "Video audio"
            Scope.Playlists -> "Playlists on $source"
            Scope.Downloads -> "Free downloads"
        }
    }
    if (!empty || mix != null) item {
        if (request !is Discovery.Search || lists || downloads) Section(heading)
        val hint = when {
            mix != null -> buildString {
                if (mix.author.isNotBlank()) append(mix.author + " · ")
                append(tracks.size.toString() + " of " + mix.size + " songs loaded")
                if (tracks.size < mix.size) {
                    append(". Unavailable songs and repeats are skipped.")
                    if (tracks.size == MIX_LIMIT || request.provider == Provider.YouTube)
                        append(" Only the loaded songs are included.")
                }
            }
            request is Discovery.Related -> "Similar songs on $source. Your queue stays as it is until you press play."
            downloads -> "Tap the download arrow to save the artist’s original file."
            else -> null
        }
        if (hint != null) Text(hint, Modifier.padding(horizontal = edge, vertical = 4.dp),
            style = type.bodyMedium, color = colors.onSurfaceVariant)
        if (selection && tracks.isNotEmpty()) OnlineActions(model, heading, tracks, page.songs, request.provider)
    }
    items(page.lists, key = { "list" + it.id }) { mix ->
        val icon = when {
            mix.artist -> R.drawable.ic_music
            mix.album -> R.drawable.ic_library
            else -> R.drawable.ic_lists
        }
        RowAction(mix.name, icon,
            listOf(mix.author, if (mix.size > 0) mix.size.toString() + if (mix.size == 1) " song" else " songs" else "")
                .filter(String::isNotBlank).joinToString(" · ")) {
            search.open(if (mix.artist) Discovery.Artist(mix.id, mix.name, request.provider)
            else Discovery.Set(mix.id, request.provider))
        }
    }
    itemsIndexed(page.songs, key = { _, hit -> hit.item.uri }) { index, hit ->
        val track = tracks[index]
        OnlineSong(hit, track, request.provider, download) {
            if (selection) model.play(tracks, index) else model.play(listOf(track))
        }
    }
    when {
        search.loading -> item {
            LoadingSongs("Loading from $source…", if (empty) 5 else 1)
        }
        search.error != null -> item {
            RowAction("Try again", R.drawable.ic_refresh, search.error) { search.retry() }
        }
        empty -> item {
            val message = when {
                lists -> "No matches on $source"
                downloads -> "No public downloads in these results"
                request is Discovery.Related -> "No related songs found"
                else -> "No streamable songs found"
            }
            RowAction(message, R.drawable.ic_music, "Try another title or choose a different service.")
        }
    }
    if (page.more && !search.loading && search.error == null) item {
        TextButton({ search.load(more = true) }, Modifier.fillMaxWidth()) { Text("Load more") }
    }
}

@Composable
internal fun OnlineSong(
    hit: StreamResult, track: Item, provider: Provider, download: OnlineDownload,
    subtitle: String = track.artist, click: () -> Unit,
) {
    val model = ui
    val cover by key(hit.item.uri, hit.cover) {
        produceState<Art?>(null) { value = Artwork.onlineCover(model.app, hit) }
    }
    val save: (@Composable () -> Unit)? = if (hit.canDownloadIn(provider)) {
        {
            Action(R.drawable.ic_download, "Download " + track.title, tint = colors.primary) {
                download.inspect(track)
            }
            Action(R.drawable.ic_more, "Options for " + track.title, size = 20.dp) { model.track(track) }
        }
    } else null
    TrackRow(track, art = cover, subtitle = subtitle, tail = save, click = click)
}

@Composable
private fun OnlineActions(
    model: Model, title: String, tracks: List<Item>, songs: List<StreamResult>, provider: Provider,
) {
    ScrollPills {
        Pill("Play all", true, R.drawable.ic_play) { model.play(tracks) }
        Pill("Save playlist", false, R.drawable.ic_plus) { model.create(tracks, title) }
        BatchDownload(songs, provider)
        Pill("Add to queue", false, R.drawable.ic_queue) { model.engine?.enqueue(tracks) }
        Pill("Shuffle", false, R.drawable.ic_shuffle) { model.play(tracks, shuffle = true) }
    }
}
