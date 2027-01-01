package com.suna.player.ui

import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.room.withTransaction
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.formatTime
import com.suna.player.playback.Sound
import com.suna.player.online.Discovery
import com.suna.player.online.Scope
import com.suna.player.online.downloadSearch
import com.suna.player.online.shareSongUrl
import com.suna.player.online.musicUrl
import kotlinx.coroutines.delay

@Composable
fun SwitchLine(title: String, value: Boolean, hint: String? = null, action: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value, role = Role.Switch, onValueChange = action)
        .padding(horizontal = edge, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = type.titleMedium)
            if (!hint.isNullOrBlank()) Text(hint, style = type.bodyMedium, color = colors.onSurfaceVariant)
        }
        Switch(checked = value, onCheckedChange = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Panels(online: OnlineSearch = ui.online) {
    val model = ui
    val engine = model.engine
    val panel = model.panel ?: return
    val selected = model.pickedItem
    val item = selected?.let { model.library.byId[it.uri] ?: it }
    fun close() { model.panel = null }
    ModalBottomSheet(onDismissRequest = ::close, containerColor = colors.surfaceContainer,
        tonalElevation = Dimensions.modalElevation, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        key(panel) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
                when (panel) {
                    Panel.Track -> if (item != null) {
                        TrackRow(item, tail = {
                            Action(if (item.mark.favorite) R.drawable.ic_liked else R.drawable.ic_heart, "Favorite",
                                active = item.mark.favorite) { model.favorite(item) }
                        }) { if (item.online) model.play(listOf(item)) else model.go(Page.Info, key = item.uri) }
                        if (model.current?.uri == item.uri && !item.needsDetails) {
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
                                ShareSongLink(url, item.provider, ::close)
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
                    Panel.Playlist -> model.pickedMix?.let { mix ->
                        Section(mix.name)
                        RowAction("Rename", R.drawable.ic_edit) {
                            close()
                            model.request = Request("Rename playlist", "Name", mix.name) {
                                model.catalog.task { model.dao.save(mix.copy(name = it)) }
                            }
                        }
                        RowAction("Choose artwork", R.drawable.ic_folder) { close(); model.choose(FileAction.Cover) }
                        RowAction("Add to queue", R.drawable.ic_queue) { close(); engine?.enqueue(model.playlistItems(mix.id)) }
                        val total = model.entries[mix.id].orEmpty().size
                        val local = model.playlistItems(mix.id).count { !it.online }
                        if (local == 0) RowAction("Export M3U8", R.drawable.ic_share,
                            "Add an accessible local recording to export this playlist.")
                        else RowAction("Export M3U8", R.drawable.ic_share,
                            if (local < total) "Only $local of $total entries are accessible local files." else null) {
                            close()
                            if (local == total) model.choose(FileAction.Export)
                            else model.request = Request("Export local files?", "The M3U8 will include $local of $total entries. Streams and missing recordings will be skipped.", button = "Export") {
                                model.choose(FileAction.Export)
                            }
                        }
                        RowAction("Delete playlist", R.drawable.ic_remove, destructive = true) {
                            close()
                            model.request = Request("Delete playlist?", "Remove “" + mix.name + "” from Suna. Your files will stay on the device.",
                                button = "Delete") {
                                if (model.route.key == mix.id) model.back()
                                model.catalog.task { model.catalog.delete(mix) }
                            }
                        }
                    }
                    Panel.Add -> {
                        Section("Add to playlist")
                        RowAction("New playlist", R.drawable.ic_plus) { model.create(model.pendingItems) }
                        model.mixes.forEach { mix ->
                            RowAction(mix.name, R.drawable.ic_lists, quantity(R.plurals.items, model.playlistItems(mix.id).size)) {
                                val items = model.pendingItems
                                model.catalog.task {
                                    model.catalog.rememberStreams(items)
                                    model.dao.add(mix.id, items.map(Item::uri))
                                    model.catalog.report("Saved to " + mix.name)
                                }
                                model.chosen = emptySet()
                                close()
                            }
                        }
                    }
                    Panel.Batch -> {
                        val items = model.pendingItems
                        Section(items.size.toString() + " selected")
                        RowAction("Play selection", R.drawable.ic_play) { model.play(items) }
                        RowAction("Add to queue", R.drawable.ic_queue) {
                            engine?.enqueue(items); model.chosen = emptySet(); close()
                        }
                        RowAction("Favorite selection", R.drawable.ic_heart) {
                            model.catalog.task {
                                model.catalog.db.withTransaction {
                                    items.forEach { item -> model.catalog.update(item.uri) { it.copy(favorite = true) } }
                                }
                            }
                            model.chosen = emptySet(); close()
                        }
                        model.pickedMix?.let { mix ->
                            RowAction("Remove from this playlist", R.drawable.ic_minus) {
                                close()
                                model.request = Request("Remove selection?", "This keeps all source files.", button = "Remove") {
                                    model.catalog.task {
                                        model.dao.removeEntries(mix.id, items.map(Item::uri))
                                    }
                                    model.chosen = emptySet()
                                }
                            }
                        }
                    }
                    Panel.Sort -> {
                        Section("Sort by")
                        sortOptions.forEach { name ->
                            RowAction(name, if (model.options[Pref.sort] == name) R.drawable.ic_tick else null) {
                                model.set(Pref.sort, name); close()
                            }
                        }
                    }
                    Panel.Presets -> {
                        Section("Your presets")
                        RowAction("Save current settings", R.drawable.ic_plus) {
                            savePreset(model, engine?.pipeline?.sound ?: Sound.parse(model.options[Pref.sound]))
                        }
                        model.options[Pref.profiles].forEach { entry ->
                            RowAction(entry.substringBefore('|'), trailing = {
                                Action(R.drawable.ic_remove, "Delete preset") {
                                    model.request = Request("Delete preset?", entry.substringBefore('|'), button = "Delete") {
                                        model.toggle(Pref.profiles, entry)
                                    }
                                }
                            })
                        }
                    }
                    Panel.Timer -> {
                        Section("Sleep timer")
                        var fade by remember { mutableStateOf(model.state.fadeSleep) }
                        val deadline = model.state.sleepUntil
                        if (deadline != null || model.state.endOfTrack) {
                            var left by remember { mutableLongStateOf(0L) }
                            val lifecycle = LocalLifecycleOwner.current.lifecycle
                            LaunchedEffect(deadline, lifecycle) {
                                if (deadline != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                                    while (true) {
                                        left = deadline - SystemClock.elapsedRealtime()
                                        if (left <= 0) break
                                        delay(1000)
                                    }
                                }
                            }
                            RowAction("Cancel timer", R.drawable.ic_close,
                                if (deadline == null) "End of track" else formatTime(left) + " left") { engine?.sleep(null); close() }
                        }
                        SwitchLine("Fade out", fade, "Lower the volume over the final 10 seconds") { fade = it }
                        listOf(5, 10, 15, 30, 45, 60, 90).forEach { minutes ->
                            RowAction("$minutes minutes", R.drawable.ic_moon) { engine?.sleep(minutes, fade = fade); close() }
                        }
                        RowAction("End of track", R.drawable.ic_next) { engine?.sleep(null, end = true, fade = fade); close() }
                    }
                    Panel.Speed -> {
                        Section("Speed and pitch")
                        Adjust("Speed", model.options[Pref.speed], 50..250, "%") { value, end ->
                            if (end) model.set(Pref.speed, value)
                        }
                        Adjust("Pitch", model.options[Pref.pitch], 60..160, "%") { value, end ->
                            if (end) model.set(Pref.pitch, value)
                        }
                        RowAction("Reset to original", R.drawable.ic_refresh) {
                            model.set(Pref.speed, 100); model.set(Pref.pitch, 100)
                        }
                    }
                    Panel.Advanced -> if (engine != null) {
                        val state = model.state
                        Section("Playback controls")
                        FlowRow(Modifier.fillMaxWidth().padding(horizontal = edge),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val step = model.options[Pref.skip].toString() + " s"
                            OutlinedButton({ engine.skip(-1) }) { Text("Back $step") }
                            OutlinedButton({ engine.skip(1) }) { Text("Forward $step") }
                        }
                        RowAction("Speed and pitch", R.drawable.ic_wave, speedLabel(model.options[Pref.speed])) {
                            model.panel = Panel.Speed
                        }
                        val a = state.loopA
                        val b = state.loopB
                        RowAction(when { a == null -> "Set loop start"; b == null -> "Set loop end"; else -> "Clear A–B loop" },
                            R.drawable.ic_repeat, if (a == null) "Repeat a section of this track"
                            else formatTime(a) + " – " + (b?.let(::formatTime) ?: "…")) { engine.loop() }
                        val current = model.current ?: return@Column
                        RowAction("Bookmark position", R.drawable.ic_bookmark) {
                            val at = engine.player.currentPosition
                            model.catalog.task { model.dao.save(Bookmark(current.uri, at, formatTime(at))) }
                        }
                        model.bookmarks.filter { it.uri == current.uri }.forEach { bookmark ->
                            RowAction(bookmark.label, R.drawable.ic_bookmark, trailing = {
                                Action(R.drawable.ic_remove, "Delete bookmark") {
                                    model.request = Request("Remove bookmark?", bookmark.label, button = "Remove") {
                                        model.catalog.task { model.dao.remove(bookmark) }
                                    }
                                }
                            }) { engine.seek(bookmark.position); close() }
                        }
                        if (current.video) RowAction("Audio and subtitles", R.drawable.ic_video) { model.panel = Panel.Tracks }
                    }
                    Panel.Tracks -> TrackPanel()
                }
            }
        }
    }
}

@Composable
private fun TrackPanel() {
    val model = ui
    val engine = model.engine ?: return
    val revision = model.state.trackRevision
    val groups = remember(revision) { engine.player.currentTracks.groups }
    val locale = LocalLocale.current.platformLocale
    for (type in listOf(C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT)) {
        val audio = type == C.TRACK_TYPE_AUDIO
        Section(if (audio) "Audio tracks" else "Subtitles")
        if (!audio) SwitchLine("Show subtitles", model.options[Pref.subtitles]) { model.set(Pref.subtitles, it) }
        var track = 0
        groups.filter { it.type == type }.forEach { group ->
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                track++
                val language = format.language?.takeUnless { it == "und" }?.let {
                    java.util.Locale.forLanguageTag(it).getDisplayName(locale).takeIf(String::isNotBlank)
                }
                val label = format.label?.takeIf(String::isNotBlank) ?: language ?:
                    (if (audio) "Audio " else "Subtitles ") + track
                val encoding = if (audio) when (format.sampleMimeType) {
                    "audio/mp4a-latm" -> "AAC"
                    "audio/mpeg" -> "MP3"
                    "audio/raw" -> "PCM"
                    else -> format.sampleMimeType?.substringAfter('/')?.uppercase(java.util.Locale.ROOT)
                } else null
                val channels = if (audio) when (format.channelCount) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    in 3..32 -> format.channelCount.toString() + " channels"
                    else -> null
                } else null
                val detail = listOfNotNull(language?.takeUnless { it == label }, encoding, channels)
                    .joinToString(" · ").takeIf(String::isNotBlank)
                RowAction(label, if (group.isTrackSelected(i)) R.drawable.ic_tick else null, detail) {
                    if (!audio) model.set(Pref.subtitles, true)
                    engine.selectTrack(type, group, i)
                    model.panel = null
                }
            }
        }
        if (track == 0) Small(if (audio) "No supported audio tracks" else "No embedded subtitles",
            Modifier.padding(horizontal = edge, vertical = 8.dp))
    }
    RowAction("Choose subtitle file", R.drawable.ic_folder, "SRT, VTT, ASS or SSA") {
        model.panel = null
        model.choose(FileAction.Subtitle)
    }
}
