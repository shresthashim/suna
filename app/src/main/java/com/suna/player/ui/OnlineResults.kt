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

internal fun LazyListScope.onlineResults(model: Model, request: Discovery) {
    val search = model.online
    val page = search.page
    val mix = page.selected
    val tracks = page.songs.map { result ->
        val saved = model.library.byId[result.item.uri]
        if (saved == null) result.item else Item(result.item.media, saved.mark)
    }
    val empty = page.lists.isEmpty() && tracks.isEmpty()
    val lists = request is Discovery.Search && request.scope == Scope.Playlists
    val downloads = request is Discovery.Search && request.scope == Scope.Downloads
    val selection = request !is Discovery.Search && !(request is Discovery.Shared && mix == null)
    val heading = when (request) {
        is Discovery.Artist -> request.name
        is Discovery.Related -> request.name + " radio"
        is Discovery.Trending -> request.genre?.let { "Trending in $it" } ?: "Trending on Audius"
        is Discovery.Set, is Discovery.Shared -> mix?.name ?: "Shared song"
        is Discovery.Search -> when (request.scope) {
            Scope.Songs -> "Songs on Audius"
            Scope.Playlists -> "Playlists on Audius"
            Scope.Downloads -> "Free downloads"
        }
    }
    if (!empty || mix != null) item {
        Section(heading)
        val hint = when {
            mix != null -> buildString {
                if (mix.author.isNotBlank()) append(mix.author + " · ")
                append(tracks.size.toString() + " of " + mix.size + " songs available")
                if (tracks.size < mix.size) {
                    append(". Skips unavailable tracks and duplicates.")
                    if (tracks.size == MIX_LIMIT) append(" Preview limited to $MIX_LIMIT songs.")
                }
            }
            request is Discovery.Related -> "Similar songs on Audius. Your queue stays as it is until you press play."
            downloads -> "Use a song’s options to save the artist’s original file."
            else -> null
        }
        if (hint != null) Text(hint, Modifier.padding(horizontal = edge, vertical = 4.dp),
            style = type.bodyMedium, color = colors.onSurfaceVariant)
        if (selection && tracks.isNotEmpty()) OnlineActions(model, heading, tracks)
    }
    items(page.lists, key = { "list" + it.id }) { mix ->
        RowAction(mix.name, if (mix.album) R.drawable.ic_library else R.drawable.ic_lists,
            listOf(mix.author, mix.size.toString() + if (mix.size == 1) " song" else " songs")
                .filter(String::isNotBlank).joinToString(" · ")) {
            search.open(Discovery.Set(mix.id))
        }
    }
    itemsIndexed(page.songs, key = { _, hit -> hit.item.uri }) { index, hit ->
        val track = tracks[index]
        val cover by produceState<Art?>(null, hit.item.uri, hit.cover) {
            value = Artwork.onlineCover(model.app, hit)
        }
        TrackRow(track, art = cover, subtitle = if (hit.downloadable) "↓  " + track.credit else track.credit) {
            if (selection) model.play(tracks, index) else model.play(listOf(track))
        }
    }
    when {
        search.loading -> item {
            LinearProgressIndicator(Modifier.padding(horizontal = edge, vertical = 12.dp).fillMaxWidth())
            Small("Loading from Audius…", Modifier.padding(horizontal = edge))
        }
        search.error != null -> item {
            RowAction("Try again", R.drawable.ic_refresh, search.error) { search.load(more = page.more) }
        }
        empty -> item {
            val message = when {
                lists -> "No public playlists found"
                downloads -> "No public downloads in these results"
                request is Discovery.Related -> "No related songs found"
                else -> "No streamable songs found"
            }
            RowAction(message, R.drawable.ic_music, "Try another title or artist on Audius.")
        }
    }
    if (page.more && !search.loading && search.error == null) item {
        TextButton({ search.load(more = true) }, Modifier.fillMaxWidth()) { Text("Load more") }
    }
}

@Composable
private fun OnlineActions(model: Model, title: String, tracks: List<Item>) {
    ScrollPills {
        Pill("Play all", true, R.drawable.ic_play) { model.play(tracks) }
        Pill("Save playlist", false, R.drawable.ic_plus) { model.create(tracks, title) }
        Pill("Add to queue", false, R.drawable.ic_queue) { model.engine?.enqueue(tracks) }
        Pill("Shuffle", false, R.drawable.ic_shuffle) { model.play(tracks, shuffle = true) }
    }
}
