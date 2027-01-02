package com.suna.player.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.fileSize
import com.suna.player.downloads.*
import com.suna.player.online.*

@Composable
internal fun TransferScreen() {
    val model = ui
    val queue = model.app.downloads
    val downloads by queue.entries.collectAsStateWithLifecycle()
    val online = model.options[Pref.online]
    var notifications by remember { mutableStateOf(true) }
    val system = remember { checkNotNull(model.app.getSystemService(NotificationManager::class.java)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications = it
    }
    var asked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(queue) {
        notifications = system.areNotificationsEnabled()
        queue.visible(true)
        onPauseOrDispose { queue.visible(false) }
    }
    val pending = downloads.filterNot { it.finished }
    val finished = downloads.filter { it.finished }.reversed()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Header("Downloads", model::back) {
            if (finished.isNotEmpty()) TextButton(queue::clearFinished) { Text("Clear history") }
        }
        LazyColumn(Modifier.widthIn(max = 800.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            if (online) {
                item {
                    SwitchLine("Download on Wi-Fi only", model.options[Pref.wifiDownloads]) {
                        model.set(Pref.wifiDownloads, it)
                    }
                }
                if (!notifications) item {
                    RowAction("Show download progress", R.drawable.ic_download, "Allow notifications on this phone") {
                        if (Build.VERSION.SDK_INT >= 33 && !asked) {
                            asked = true
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val settings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, model.app.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            try {
                                model.app.startActivity(settings)
                            } catch (_: ActivityNotFoundException) {
                                model.catalog.report("Open Android settings to enable Suna notifications")
                            }
                        }
                    }
                }
            }
            if (model.library.hasDownloads) item {
                RowAction("Saved music", R.drawable.ic_library, "Open files in $MUSIC_DOWNLOADS") {
                    model.go(Page.Collection, "Downloads")
                }
            }
            if (downloads.isEmpty()) item {
                Empty("No downloads in progress",
                    if (online) "Tap a song’s download arrow to save it. You can leave Suna while it downloads."
                    else "Your saved songs are still available in the library.",
                    if (online) "Find songs" else "Open library") {
                    model.home(if (online) Page.Online else Page.Library)
                }
            }
            if (pending.isNotEmpty()) {
                item { Section("In queue · ${pending.size}") }
                items(pending, key = { it.id }) { TransferRow(it, queue) }
            }
            if (finished.isNotEmpty()) {
                item { Section("Recent") }
                items(finished, key = { it.id }) { TransferRow(it, queue) }
                item {
                    Small("Clearing this list keeps your files on the device.",
                        Modifier.padding(horizontal = edge, vertical = 12.dp), max = 2)
                }
            }
        }
    }
}

@Composable
private fun TransferRow(entry: Transfer, queue: DownloadQueue) {
    val model = ui
    val item = entry.song.item
    val state = entry.state
    val saved = entry.saved
    val done = entry.reading.bytes
    val size = entry.original?.bytes ?: -1L
    val label = when (state) {
        TransferState.Queued -> "Queued"
        TransferState.Checking -> "Checking availability"
        TransferState.Saving -> listOfNotNull(
            if (done == 0L) "Connecting…" else if (size > 0) fileSize(done) + " of " + fileSize(size) else fileSize(done),
            entry.reading.takeIf { it.bytesPerSecond > 0 }?.rateLabel, entry.reading.timeLabel,
        ).joinToString(" · ")
        TransferState.Complete -> if (saved == null) "Saved" else
            listOfNotNull("Saved", saved.audio?.codec, fileSize(saved.file.size)).joinToString(" · ")
        else -> entry.message.orEmpty()
    }
    val active = entry.active
    Surface(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 4.dp),
        color = if (active) colors.surfaceContainerHigh else colors.surfaceContainer,
        shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(start = 16.dp, top = 10.dp, end = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Line(item.title, style = type.titleMedium)
                    Small(item.artist)
                }
                when {
                    saved != null -> Action(R.drawable.ic_info, "File details for ${item.title}") { model.download.show(entry) }
                    entry.alternative != null || !entry.inMusic && entry.finished ->
                        TextButton({ model.download.show(entry) }) { Text(if (entry.alternative != null) "Formats" else "Choose again") }
                    state == TransferState.Failed || state == TransferState.Paused || state == TransferState.Waiting ->
                        Action(R.drawable.ic_refresh, "Restart ${item.title}", active = true) { queue.restart(entry.id) }
                    entry.inMusic -> Action(R.drawable.ic_pause, "Pause ${item.title}") { queue.pause(entry.id) }
                }
                if (saved == null) Action(R.drawable.ic_close,
                    if (entry.finished) "Remove ${item.title}" else "Cancel ${item.title}") { queue.cancel(entry.id) }
            }
            if (active) {
                val track = Modifier.fillMaxWidth().padding(end = 8.dp, top = 10.dp, bottom = 10.dp)
                if (size > 0) LinearProgressIndicator({ (done.toFloat() / size).coerceIn(0f, 1f) }, track)
                else LinearProgressIndicator(track)
            }
            Text(label, Modifier.padding(end = 8.dp), style = type.bodySmall,
                color = when {
                    state == TransferState.Failed -> colors.error
                    active || saved != null -> colors.primary
                    else -> colors.onSurfaceVariant
                })
        }
    }
}

@Composable
internal fun BatchDownload(songs: List<StreamResult>, provider: Provider, compact: Boolean = false) {
    val model = ui
    val files = remember(songs, provider) {
        songs.filter { it.canDownloadIn(provider) }.distinctBy { it.item.uri }.take(QUEUE_LIMIT)
    }
    if (Build.VERSION.SDK_INT < 29 || files.isEmpty()) return
    var confirm by remember(files) { mutableStateOf(false) }
    if (compact) Action(R.drawable.ic_download, "Download mix") { confirm = true }
    else Pill("Download", false, R.drawable.ic_download) { confirm = true }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Save to Music") },
        text = {
            val selection = when {
                files.size == 1 -> "one song"
                songs.size > QUEUE_LIMIT -> "the first ${files.size} eligible songs"
                else -> "${files.size} songs"
            }
            val source = if (provider == Provider.YouTube) "the best available format" else "each artist’s original file"
            Text("Queue $selection from the loaded list. Suna checks availability and saves $source to $MUSIC_DOWNLOADS, " +
                "one song at a time. " + if (model.options[Pref.wifiDownloads]) "Wi-Fi only is on."
                else "Downloads can use mobile data. You can leave Suna while they finish.")
        },
        confirmButton = {
            Button({
                confirm = false
                val added = model.app.downloads.enqueueBatch(files, provider)
                if (added < files.size) model.catalog.report("Queued $added of ${files.size}. Skipped repeats or a full queue.")
                model.go(Page.Transfers)
            }) { Text("Queue ${files.size}") }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
    )
}
