package com.suna.player.ui

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.domain.fileSize
import com.suna.player.online.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

/** One listener-initiated transfer at a time. The screen model survives rotation. */
internal class OnlineDownload(
    private val model: Model,
    private val scope: CoroutineScope,
    private val inspectFile: suspend (String) -> Original = model.app.music::inspectAudio,
    private val transfer: OriginalTransfer = model.app.music.saveAudio,
) {
    private var job: Job? = null
    private var pending: Original? = null
    private val _written = MutableStateFlow(0L)
    val written = _written.asStateFlow()
    var checking by mutableStateOf(false)
        private set
    var offer by mutableStateOf<Original?>(null)
        private set
    var saving by mutableStateOf<Original?>(null)
        private set
    var saved by mutableStateOf<SavedOriginal?>(null)
        private set

    fun cancel() {
        job?.cancel()
        pending = null
        checking = false
        offer = null
        saving = null
        saved = null
    }

    fun inspect(item: Item) {
        if (!item.online || !model.app.onlineEnabled || saving != null) return
        cancel()
        checking = true
        job = scope.launch {
            try {
                val found = withTimeoutOrNull(40_000) { inspectFile(item.uri) } ?: throw IOException()
                ensureActive()
                if (found.track.item.uri != item.uri || !found.track.downloadable) throw DownloadUnavailable()
                if (model.app.onlineEnabled) {
                    offer = if (item.provider == Provider.YouTube && !item.needsDetails)
                        found.copy(track = found.track.copy(item = item)) else found
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) report(e)
            } finally {
                if (isActive) checking = false
            }
        }
    }

    fun chooseFormat(format: DownloadFormat) {
        val current = offer ?: return
        if (format in current.choices) offer = current.choose(format)
    }

    fun useRanges(enabled: Boolean) {
        val current = offer ?: return
        if (current.canUseRanges) offer = current.copy(parallel = enabled)
    }

    fun chooseLocation() {
        val original = offer ?: return
        offer = null
        if (!model.app.onlineEnabled) return
        pending = original
        model.picker.original(original)
    }

    fun saveInMusic() {
        val original = offer ?: return
        if (Build.VERSION.SDK_INT < 29) return
        offer = null
        if (model.app.onlineEnabled) start(original, null)
    }

    fun save(id: String, uri: Uri?) {
        val original = pending
        pending = null
        if (uri == null) return
        if (!model.app.onlineEnabled || original == null || original.track.item.uri != id || uri.scheme != "content") {
            model.catalog.report("Download expired. Open the song’s options and try again.")
            return
        }
        start(original, uri)
    }

    private fun start(original: Original, uri: Uri?) {
        saving = original
        _written.value = 0L
        job = scope.launch {
            try {
                val result = model.app.saveToDevice(original, uri, { model.app.onlineEnabled }, transfer) {
                    if (isActive) _written.value = it
                }
                ensureActive()
                model.catalog.scan(change = true)
                saved = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) report(e)
            } finally {
                if (isActive) saving = null
            }
        }
    }

    private fun report(error: Exception) {
        model.catalog.report(when {
            error is OriginalTooLarge -> "The audio file exceeds 256 MiB."
            error is UnavailableMusic -> "This recording isn’t available to download right now."
            error is DownloadUnavailable || error is CatalogError && error.status in setOf(401, 403, 404) ->
                "This track has no public download in a supported audio format."
            else -> "Couldn’t save the audio. Check your connection and storage space."
        })
    }
}

@Composable
internal fun DownloadProgress(download: OnlineDownload) {
    download.offer?.let { return DownloadOffer(it, download) }
    download.saved?.let { return DownloadReceipt(it, download) }
    val file = download.saving
    if (!download.checking && file == null) return
    val done by download.written.collectAsState()
    AlertDialog(onDismissRequest = download::cancel, properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (file == null) "Checking availability" else "Downloading") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (file != null) Line(file.track.item.title, max = 2)
                val amount = if (done == 0L) "0 KB" else fileSize(done)
                if (file != null && file.bytes > 0) {
                    LinearProgressIndicator({ (done.toFloat() / file.bytes).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                    Text(amount + " of " + fileSize(file.bytes))
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (file != null) Text(amount)
                }
            }
        },
        confirmButton = { TextButton(download::cancel) { Text("Cancel") } })
}

@Composable
private fun DownloadOffer(file: Original, download: OnlineDownload) {
    val youtube = file.track.item.provider == Provider.YouTube
    val direct = Build.VERSION.SDK_INT >= 29
    AlertDialog(onDismissRequest = download::cancel,
        icon = { Glyph(R.drawable.ic_download, tint = colors.primary) },
        title = { Text(if (youtube) "Download audio" else "Download original") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Line(file.track.item.title, max = 2)
                Small(file.track.item.artist, max = 2)
                Spacer(Modifier.height(12.dp))
                if (file.choices.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        file.choices.forEach { choice ->
                            val label = if (choice.type == OriginalType.Opus) "Opus" else "M4A"
                            Pill(label, choice.type == file.type) { download.chooseFormat(choice) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val size = when {
                    file.bytes <= 0 -> "Up to 256 MiB"
                    file.repackOpus -> "≈ " + fileSize(file.bytes)
                    else -> fileSize(file.bytes)
                }
                val format = when {
                    file.repackOpus -> "Opus"
                    youtube && file.type == OriginalType.M4a -> "M4A (AAC)"
                    else -> file.type.extension.uppercase()
                }
                val rate = if (file.bitrate > 0) "  ·  " + ((file.bitrate + 500) / 1000) + " kbps" else ""
                Text(format + rate + "  ·  " + size, color = colors.primary)
                if (file.canUseRanges) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().toggleable(file.parallel, role = Role.Switch,
                        onValueChange = download::useRanges), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Parallel download", style = type.titleSmall)
                            Text("Two requests may be faster on some networks.",
                                style = type.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Switch(checked = file.parallel, onCheckedChange = null)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (direct) "Save to $MUSIC_DOWNLOADS on this device or choose another folder."
                    else "Choose a local folder on this device.")
            }
        },
        confirmButton = {
            if (direct) Button(download::saveInMusic) { Text("Save to Music") }
            else Button(download::chooseLocation) { Text("Choose location") }
        },
        dismissButton = {
            if (direct) TextButton(download::chooseLocation) { Text("Choose location") }
            else TextButton(download::cancel) { Text("Cancel") }
        })
}

@Composable
private fun DownloadReceipt(saved: SavedOriginal, download: OnlineDownload) {
    val model = ui
    val file = saved.file
    val local = model.library.byId[file.uri]
    AlertDialog(onDismissRequest = download::cancel,
        icon = { Glyph(R.drawable.ic_tick, tint = colors.primary) },
        title = { Text("Download saved") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Line(file.file, max = 3)
                Small((if (saved.inMusic) "$MUSIC_DOWNLOADS  ·  " else "") + fileSize(file.size), max = 2)
                Spacer(Modifier.height(16.dp))
                val track = saved.audio
                if (track == null) Text("Audio details unavailable on this device.")
                else {
                    Text("File quality", style = type.labelMedium, color = colors.primary)
                    Text((listOf(track.codec) + track.audioDetails()).joinToString(" · "), style = type.bodyLarge)
                }
                Spacer(Modifier.height(12.dp))
                Text(if (saved.inMusic) "Find this file offline in Library → Downloads."
                    else "Open it from Files or share its folder with Suna in Settings.")
            }
        },
        confirmButton = {
            if (local != null) Button({
                download.cancel()
                model.play(listOf(local))
            }) { Text("Play now") }
            else Button(download::cancel) { Text("Done") }
        },
        dismissButton = { if (local != null) TextButton(download::cancel) { Text("Done") } })
}
