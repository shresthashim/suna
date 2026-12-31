package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.data.StreamInfo
import com.suna.player.data.inspectStreams
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.*

internal fun listeningTime(seconds: Long): String = buildList {
    fun addUnit(number: Long, unit: String) {
        if (number > 0) add("$number $unit" + if (number == 1L) "" else "s")
    }
    addUnit(seconds / 3600, "hour")
    addUnit(seconds / 60 % 60, "minute")
    addUnit(seconds % 60, "second")
    if (isEmpty()) add("0 seconds")
}.joinToString(" ")

@Composable
fun InfoScreen(uri: String) {
    val model = ui
    val item = model.library.byId[uri] ?: model.state.current?.takeIf { it.uri == uri }
    val file = item?.media
    Column(Modifier.fillMaxSize()) {
        Header("File details", model::back)
        if (item == null || file == null) {
            Empty("File unavailable", "Refresh your library or check storage access.")
            return@Column
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            TrackRow(item) { model.play(listOf(item)) }
            Section("Library details")
            Small("Edits stay in Suna. Your original file is unchanged.", Modifier.padding(horizontal = edge), 3)
            RowAction("Title", R.drawable.ic_edit, item.title) {
                model.request = Request("Edit title", "Title", item.title) { title ->
                    model.mark(item) { it.copy(title = title) }
                }
            }
            RowAction("Artist", R.drawable.ic_edit, item.artist) {
                model.request = Request("Edit artist", "Artist", item.artist) { artist ->
                    model.mark(item) { it.copy(artist = artist) }
                }
            }
            RowAction("Album", R.drawable.ic_edit, item.album) {
                model.request = Request("Edit album", "Album", item.album) { album ->
                    model.mark(item) { it.copy(album = album) }
                }
            }
            if (item.video) SwitchLine("Music video", item.musicVideo) { enabled ->
                model.mark(item) { it.copy(musicVideo = enabled) }
            }
            if (item.mark.run { title != null || artist != null || album != null || musicVideo != null }) {
                RowAction("Reset library details", R.drawable.ic_refresh) {
                    model.request = Request("Reset edits?", "Use the file metadata and automatic classification.", button = "Reset") {
                        model.mark(item) { it.copy(title = null, artist = null, album = null, musicVideo = null) }
                    }
                }
            }
            val streams by produceState(emptyList<StreamInfo>(), file.uri, file.modified) {
                value = model.app.inspectStreams(file)
            }
            val duration = item.duration.takeIf { it > 0 } ?: streams.maxOfOrNull { it.durationMs }
            Section("Source")
            RowAction(file.file, R.drawable.ic_folder, file.folder)
            RowAction(file.mime.ifBlank { "Media" }, R.drawable.ic_info,
                listOfNotNull(fileSize(file.size), duration?.takeIf { it > 0 }?.let(::formatTime),
                    file.genre.takeIf { it.isNotBlank() },
                    if (file.bitrate > 0) (file.bitrate/1000).toString() + " kbps" else null,
                    if (file.width > 0 && streams.none { it.width > 0 }) file.width.toString() + " × " + file.height else null).joinToString(" · "))
            streams.forEach { stream -> StreamRow(stream) }
            if (item.uri == model.current?.uri) {
                model.engine?.let { engine ->
                    val tags by engine.tags.collectAsStateWithLifecycle()
                    if (tags.audio.isNotEmpty() && streams.none { it.audio }) RowAction("Audio codec", subtitle = tags.audio)
                    if (tags.video.isNotEmpty() && streams.none { it.video }) RowAction("Video codec", subtitle = tags.video)
                    tags.gain?.let { RowAction("ReplayGain", subtitle = "$it dB") }
                }
            }
            RowAction("Hide from library", R.drawable.ic_minus) {
                model.request = Request("Hide this file?", "You can show it again in Media library settings.", button = "Hide") {
                    model.mark(item) { it.copy(hidden = true) }
                    model.back()
                }
            }
        }
    }
}

@Composable
private fun StreamRow(stream: StreamInfo) {
    val (kind, icon) = when {
        stream.video -> "Video" to R.drawable.ic_video
        stream.audio -> "Audio" to R.drawable.ic_music
        else -> "Subtitles" to R.drawable.ic_lyrics
    }
    val details = buildList {
        if (stream.width > 0 && stream.height > 0) add(stream.width.toString() + " × " + stream.height)
        if (stream.fps > 0) add(stream.fps.toString() + " fps")
        if (stream.rate > 0) add((stream.rate / 1000f).toString().removeSuffix(".0") + " kHz")
        when (stream.channels) {
            1 -> add("Mono")
            2 -> add("Stereo")
            in 3..Int.MAX_VALUE -> add(stream.channels.toString() + " channels")
        }
        if (stream.bitrate >= 1000) add((stream.bitrate / 1000).toString() + " kbps")
        stream.language?.let { add(java.util.Locale.forLanguageTag(it).displayLanguage.ifBlank { it }) }
    }
    RowAction(kind + " · " + stream.codec, icon, details.joinToString(" · ").ifEmpty { null })
}
