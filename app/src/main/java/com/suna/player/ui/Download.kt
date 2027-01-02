package com.suna.player.ui

import android.net.Uri
import android.os.Build
import com.suna.player.downloads.*
import kotlinx.coroutines.flow.first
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

/** Dialog state only. Minimizing or destroying this screen leaves the application queue intact. */
internal class OnlineDownload(
    private val model: Model,
    private val scope: CoroutineScope,
    private val inspectFile: suspend (String) -> Original = model.app.music::inspectAudio,
    private val transfer: OriginalTransfer = model.app.music.saveAudio,
) {
    private var job: Job? = null
    private var pending: Original? = null
    private var focused: Long? = null
    var queued by mutableStateOf(false)
        private set
    private val _progress = MutableStateFlow(DownloadReading())
    val progress = _progress.asStateFlow()
    private var preferredFast: Boolean? = null
    var checking by mutableStateOf(false)
        private set
    var offer by mutableStateOf<Original?>(null)
        private set
    var reason by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf<Original?>(null)
        private set
    var saved by mutableStateOf<SavedOriginal?>(null)
        private set

    fun cancel() {
        focused?.let { model.app.downloads.cancel(it) }
        minimize()
    }

    fun minimize() {
        focused = null
        job?.cancel()
        pending = null
        checking = false
        queued = false
        offer = null
        reason = null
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
                    // Keep the listener's labels but use the recording's own length for packet checks.
                    val recording = if (item.provider == Provider.YouTube && !item.needsDetails) {
                        val labeled = item.copy(media = item.media.copy(duration = found.track.item.duration))
                        found.copy(track = found.track.copy(item = labeled))
                    } else found
                    offer = recording.withPreference()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive && model.app.onlineEnabled) model.catalog.report(downloadMessage(item.provider, e))
            } finally {
                if (isActive) checking = false
            }
        }
    }

    private fun Original.withPreference(): Original {
        val fast = preferredFast ?: (model.app.settings.values.value?.get(Pref.fastDownload) == true)
        return copy(parallel = canUseRanges && fast)
    }

    fun chooseFormat(format: DownloadFormat) {
        val current = offer ?: return
        if (format in current.choices) offer = current.choose(format).withPreference()
    }

    fun fastDownload(enabled: Boolean) {
        val current = offer ?: return
        if (!current.canUseRanges) return
        preferredFast = enabled
        offer = current.copy(parallel = enabled)
        // Dispatch writes in tap order, independently of dialog cancellation and rotation.
        model.app.scope.launch {
            try {
                model.app.settings.set(Pref.fastDownload, enabled)
            } catch (_: IOException) {
                model.catalog.report("Couldn’t remember Fast Download")
            }
        }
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

    fun show(entry: Transfer) {
        minimize()
        when {
            entry.saved != null -> saved = entry.saved
            entry.alternative != null -> {
                reason = entry.message
                offer = entry.alternative.withPreference()
            }
            entry.state == TransferState.Failed -> inspect(entry.song.item)
            entry.original != null && entry.active -> follow(entry.id, entry.original)
        }
    }

    private fun start(original: Original, uri: Uri?) {
        val id = model.app.downloads.enqueue(original, uri, inspectFile, transfer)
        if (id == null) {
            model.catalog.report("Already queued or the download queue is full")
            return
        }
        follow(id, original)
    }

    private fun follow(id: Long, original: Original) {
        saving = original
        focused = id
        reason = null
        _progress.value = DownloadReading()
        job = scope.launch {
            val result = model.app.downloads.entries.first { entries ->
                val item = entries.find { it.id == id }
                queued = item?.state == TransferState.Queued
                _progress.value = item?.reading ?: DownloadReading()
                item == null || item.finished || item.state == TransferState.Paused || item.state == TransferState.Waiting
            }.find { it.id == id }
            ensureActive()
            focused = null
            saving = null
            if (result == null || !model.app.onlineEnabled) return@launch
            when {
                result.saved != null -> saved = result.saved
                result.alternative != null -> {
                    reason = result.message
                    offer = result.alternative.withPreference()
                }
                result.message != null -> model.catalog.report(result.message)
            }
        }
    }
}

@Composable
internal fun DownloadProgress(download: OnlineDownload) {
    download.offer?.let { return DownloadOffer(it, download) }
    download.saved?.let { return DownloadReceipt(it, download) }
    val file = download.saving
    if (!download.checking && file == null) return
    val progress by download.progress.collectAsState()
    AlertDialog(onDismissRequest = download::minimize, properties = DialogProperties(dismissOnClickOutside = false),
        icon = { Glyph(R.drawable.ic_download, tint = colors.primary) },
        title = { Text(when {
            file == null -> "Checking availability"
            download.queued -> "In queue"
            else -> "Downloading"
        }) },
        text = {
            if (file == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (download.queued) Text(file.track.item.title)
            else TransferDetails(file, progress)
        },
        confirmButton = {
            if (file != null) Button(download::minimize) { Text("Run in background") }
        },
        dismissButton = { TextButton(download::cancel) { Text("Cancel") } })
}

@Composable
private fun TransferDetails(file: Original, reading: DownloadReading) {
    val done = reading.bytes
    val known = file.bytes > 0
    val amount = if (done == 0L) "0 KB" else fileSize(done)
    var waiting by remember(reading) { mutableStateOf(false) }
    LaunchedEffect(reading) {
        delay(5_000)
        waiting = true
    }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Line(file.track.item.title, max = 2)
            Small(file.track.item.artist, max = 2)
        }
        if (known) {
            LinearProgressIndicator({ (done.toFloat() / file.bytes).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
            Text("$amount of " + fileSize(file.bytes), style = type.bodyMedium)
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(amount, style = type.bodyMedium)
        }
        val info = when {
            known && done >= file.bytes -> "Finishing…"
            waiting -> "Waiting for data…"
            done == 0L -> "Connecting…"
            reading.bytesPerSecond == 0L -> "Measuring speed…"
            else -> listOfNotNull(reading.rateLabel, reading.timeLabel).joinToString("  ·  ")
        }
        Text(info, style = type.titleSmall, color = colors.primary)
    }
}

@Composable
private fun DownloadOffer(file: Original, download: OnlineDownload) {
    val youtube = file.track.item.provider == Provider.YouTube
    val direct = Build.VERSION.SDK_INT >= 29
    val reason = download.reason
    AlertDialog(onDismissRequest = download::cancel,
        icon = { Glyph(R.drawable.ic_download, tint = colors.primary) },
        title = { Text(when {
            reason != null -> "Try another format"
            youtube -> "Download audio"
            else -> "Download original"
        }) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Line(file.track.item.title, max = 2)
                Small(file.track.item.artist, max = 2)
                Spacer(Modifier.height(12.dp))
                if (reason != null) {
                    Text(reason, style = type.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                }
                if (file.choices.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        file.choices.forEach { choice ->
                            Pill(choice.type.label, choice.type == file.type) { download.chooseFormat(choice) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val size = when {
                    file.bytes <= 0 -> "Up to 256 MiB"
                    file.repackOpus -> "≈ " + fileSize(file.bytes)
                    else -> fileSize(file.bytes)
                }
                val format = if (youtube && file.type == OriginalType.M4a) "M4A (AAC)" else file.type.label
                val rate = if (file.bitrate > 0) "  ·  " + ((file.bitrate + 500) / 1000) + " kbps" else ""
                Text(format + rate + "  ·  " + size, color = colors.primary)
                if (youtube && file.type == OriginalType.Aac) {
                    Text("Suna checks the full track before saving it as an .aac file.",
                        style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
                if (file.canUseRanges) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(file.parallel, role = Role.Switch,
                        onValueChange = download::fastDownload), verticalAlignment = Alignment.CenterVertically) {
                        Text("Fast Download", Modifier.weight(1f).padding(end = 12.dp), style = type.titleSmall)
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
