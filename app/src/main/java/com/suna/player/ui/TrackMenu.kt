package com.suna.player.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.online.Discovery
import com.suna.player.online.Scope
import com.suna.player.online.downloadSearch
import com.suna.player.online.musicUrl
import com.suna.player.online.shareSongUrl

@Composable
internal fun TrackMenu(item: Item, online: OnlineSearch, close: () -> Unit) {
    val window = LocalWindowInfo.current.containerDpSize.height
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Keep the full window for Material's drag anchors. Only bound the content below the handle.
    val limit = minOf(620.dp, window * (if (window < 500.dp) .86f else .78f) - navigation - 48.dp)
    val pinHeader = limit >= 240.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.fillMaxWidth().heightIn(max = limit.coerceAtLeast(96.dp))) {
        if (pinHeader) TrackMenuHeader(item)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState(), overscrollEffect = null)
            .padding(bottom = 16.dp)) {
            if (!pinHeader) TrackMenuHeader(item)
            TrackActions(item, online, close)
        }
    }
}

@Composable
private fun TrackMenuHeader(item: Item) {
    val model = ui
    TrackRow(item, tail = {
        Action(if (item.mark.favorite) R.drawable.ic_liked else R.drawable.ic_heart, "Favorite",
            active = item.mark.favorite) { model.favorite(item) }
    }) { if (item.online) model.play(listOf(item)) else model.go(Page.Info, key = item.uri) }
    HorizontalDivider(color = colors.outlineVariant)
}

@Composable
private fun TrackActions(item: Item, online: OnlineSearch, close: () -> Unit) {
    val model = ui
    val engine = model.engine
    val isCurrent by remember(model, item.uri) { derivedStateOf { model.state.current?.uri == item.uri } }
    if (isCurrent && !item.needsDetails) {
        RowAction("Other versions", R.drawable.ic_refresh,
            if (item.online) "Search ${item.provider.label} for this recording" else "Find another copy on this device") {
            model.go(Page.Versions, key = item.uri)
        }
    }
    RowAction("Play next", R.drawable.ic_next) { engine?.enqueue(listOf(item), true); close() }
    RowAction("Add to queue", R.drawable.ic_queue) { engine?.enqueue(listOf(item)); close() }
    RowAction("Add to playlist", R.drawable.ic_plus) { model.addTo(listOf(item)) }
    if (item.video) {
        RowAction("Listen as audio", R.drawable.ic_headphones) {
            if (model.current?.uri == item.uri) {
                engine?.listen(true)
                if (model.route.page != Page.Player) model.go(Page.Player)
                close()
            } else model.play(listOf(item), listen = true)
        }
        SwitchLine("Music video", item.musicVideo) { on -> model.mark(item) { it.copy(musicVideo = on) } }
    }
    if (item.online) {
        val details = model.catalog.detailsFor(item.uri)
        RowAction("Song radio", R.drawable.ic_radio, "Preview related tracks on ${item.provider.label}") {
            model.go(Page.Online)
            online.open(Discovery.Related(item.uri, item.title))
        }
        if (!item.needsDetails) RowAction("More from this artist", R.drawable.ic_music, item.artist) {
            model.go(Page.Online)
            val artist = details?.uploader
            online.open(if (artist != null && (item.provider == Provider.YouTube || item.album == "Audius"))
                Discovery.Artist(artist, item.media.artist, item.provider)
            else Discovery.Search(item.media.artist.take(120), Scope.Songs, item.provider))
        }
        if (item.provider == Provider.Audius && details?.downloadable == true) {
            RowAction("Download original", R.drawable.ic_download, "Available from the artist on Audius") {
                close()
                model.download.inspect(item)
            }
        } else item.downloadSearch()?.let { search ->
            RowAction("Find a download on Audius", R.drawable.ic_download,
                "Search by title and artist, then choose a recording.") {
                model.go(Page.Online)
                online.open(search)
            }
        }
        if (item.provider == Provider.YouTube) {
            val context = LocalContext.current
            RowAction("Open in YouTube Music", R.drawable.ic_external) {
                close()
                model.openSong(context, item)
            }
            RowAction("Try Audius", R.drawable.ic_search,
                if (item.needsDetails) "Open Audius search" else "Search Audius for this title and artist") {
                close()
                model.tryAudius(item)
            }
        }
        (musicUrl(item.uri) ?: shareSongUrl(details?.permalink))?.let { url ->
            ShareSongLink(url, item.provider, close)
        }
        if (item.needsDetails) RowAction("Refresh song details", R.drawable.ic_refresh) {
            close()
            online.refresh(listOf(item))
        }
    } else {
        RowAction("Song radio", R.drawable.ic_radio, "Preview a mix from your device") {
            model.go(Page.Radio, key = item.uri)
        }
        RowAction("Go to artist", R.drawable.ic_music, item.artist) { model.go(Page.Collection, "Artists", item.artist) }
        RowAction("Go to album", R.drawable.ic_library, item.album) { model.go(Page.Collection, "Albums", item.album) }
        RowAction("File details", R.drawable.ic_info) { model.go(Page.Info, key = item.uri) }
    }
    if (model.route.title == "Playlist") {
        val id = model.route.key
        RowAction("Remove from playlist", R.drawable.ic_minus) {
            close()
            model.request = Request("Remove from playlist?", item.title, button = "Remove") {
                model.catalog.task { model.dao.removeEntries(id, listOf(item.uri)) }
            }
        }
    }
}
