package com.suna.player.ui

import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.suna.player.data.Item
import com.suna.player.data.online
import com.suna.player.online.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.util.Locale

private fun size(bytes: Long) = String.format(Locale.getDefault(), "%.1f MB", bytes / 1_000_000.0)

/** A transfer is tied to the UI. No service, background retries, shared caches or storage permissions. */
internal class OnlineDownload(private val model: Model, private val scope: CoroutineScope) {
    private var job: Job? = null
    private var pending: Original? = null
    private val _written = MutableStateFlow(0L)
    val written = _written.asStateFlow()
    var checking by mutableStateOf(false)
        private set
    var saving by mutableStateOf<Original?>(null)
        private set

    fun cancel() {
        job?.cancel()
        pending = null
        checking = false
        saving = null
    }

    fun inspect(item: Item) {
        if (!item.online || !model.app.onlineEnabled) return
        cancel()
        checking = true
        job = scope.launch {
            try {
                val found = withTimeoutOrNull(25_000) { model.app.audius.inspectOriginal(item.uri) } ?: throw IOException()
                ensureActive()
                if (!model.app.onlineEnabled) return@launch
                val label = found.type.extension.uppercase()
                val amount = if (found.bytes > 0) size(found.bytes) else "size unknown, up to 256 MiB"
                model.request = Request("Download original?",
                    found.track.item.title + "\n$label · $amount\n\nChoose a local folder. Save in Music to find it in your device library.",
                    button = "Choose location") {
                    if (model.app.onlineEnabled) {
                        pending = found
                        model.picker.original(found)
                    }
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

    fun save(id: String, uri: Uri?) {
        val original = pending
        pending = null
        if (uri == null) return
        if (!model.app.onlineEnabled || original == null || original.track.item.uri != id || uri.scheme != "content") {
            model.catalog.report("Download expired. Open the song’s options and try again.")
            return
        }
        saving = original
        _written.value = 0L
        job = scope.launch {
            // If cancellation races a blocked read, only the thread owning the document can
            // clean it up. A cancellation before the first byte still leaves a picker stub.
            val claimed = AtomicBoolean()
            try {
                model.app.audius.saveOriginal(original, { copy ->
                    if (!claimed.compareAndSet(false, true)) throw IOException()
                    // ACTION_CREATE_DOCUMENT returns a new document. Refuse to touch any existing data.
                    try {
                        val fd = model.app.contentResolver.openFileDescriptor(uri, "rw") ?: throw IOException()
                        ParcelFileDescriptor.AutoCloseOutputStream(fd).use { output ->
                            if (output.channel.size() != 0L) throw IOException()
                            try {
                                copy(output)
                            } catch (e: Exception) {
                                runCatching { output.channel.truncate(0) }
                                throw e
                            }
                        }
                    } catch (e: Exception) {
                        removeEmptyOutput(uri)
                        throw e
                    }
                }) { _written.value = it }
                ensureActive()
                model.catalog.scan()
                model.catalog.report(if (model.access.audio) "Download saved" else
                    "Download saved. Share its folder with Suna to listen offline.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) report(e)
            } finally {
                if (isActive) saving = null
                if (claimed.compareAndSet(false, true)) {
                    withContext(NonCancellable + Dispatchers.IO) { removeEmptyOutput(uri) }
                }
            }
        }
    }

    /** Only an empty ACTION_CREATE_DOCUMENT result from Android's local providers is eligible. */
    private fun removeEmptyOutput(uri: Uri) {
        if (uri.authority !in setOf("com.android.externalstorage.documents", "com.android.providers.downloads.documents")) return
        val resolver = model.app.contentResolver
        runCatching {
            if (DocumentsContract.isDocumentUri(model.app, uri) &&
                resolver.openFileDescriptor(uri, "r")?.use { it.statSize == 0L } == true) {
                DocumentsContract.deleteDocument(resolver, uri)
            }
        }
    }

    private fun report(error: Exception) {
        model.catalog.report(when {
            error is OriginalTooLarge -> "The original file exceeds 256 MiB."
            error is DownloadUnavailable || error is CatalogError && error.status in setOf(401, 403, 404) ->
                "This track has no public download in a supported audio format."
            else -> "Couldn’t download the original. Check your connection and storage space."
        })
    }
}

@Composable
internal fun DownloadProgress(download: OnlineDownload) {
    val file = download.saving
    if (!download.checking && file == null) return
    val done by download.written.collectAsState()
    AlertDialog(onDismissRequest = download::cancel, properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (file == null) "Checking availability" else "Downloading") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (file != null) Text(file.track.item.title)
                if (file != null && file.bytes > 0) {
                    LinearProgressIndicator({ (done.toFloat() / file.bytes).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                    Text(size(done) + " of " + size(file.bytes))
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (file != null) Text(size(done))
                }
            }
        },
        confirmButton = { TextButton(download::cancel) { Text("Cancel") } })
}
