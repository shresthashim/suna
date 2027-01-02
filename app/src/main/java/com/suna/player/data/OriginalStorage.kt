package com.suna.player.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as Columns
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import com.suna.player.online.MAX_ORIGINAL
import com.suna.player.online.Original
import com.suna.player.online.OriginalTooLarge
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*

internal typealias OriginalTransfer = suspend (
    file: Original,
    destination: (write: (OutputStream) -> Unit) -> Unit,
    progress: (Long) -> Unit,
) -> Unit

internal data class SavedOriginal(val file: Media, val audio: StreamInfo?, val inMusic: Boolean)

@RequiresApi(29)
private fun Context.createPending(file: Original): Uri {
    val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val values = ContentValues().apply {
        put(Columns.DISPLAY_NAME, file.filename)
        put(Columns.MIME_TYPE, file.type.mime)
        put(Columns.RELATIVE_PATH, "$MUSIC_DOWNLOADS/")
        put(Columns.IS_PENDING, 1)
    }
    return contentResolver.insert(collection, values) ?: throw IOException()
}

@RequiresApi(29)
private fun Context.publish(uri: Uri) {
    val values = ContentValues().apply { put(Columns.IS_PENDING, 0) }
    if (contentResolver.update(uri, values, null, null) != 1) throw IOException()
}

/** Only Android's local providers can supply a disposable empty picker result. */
private fun Context.removeEmptyDocument(uri: Uri) {
    if (uri.authority !in setOf("com.android.externalstorage.documents", "com.android.providers.downloads.documents")) return
    runCatching {
        if (DocumentsContract.isDocumentUri(this, uri) &&
            contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize == 0L } == true) {
            DocumentsContract.deleteDocument(contentResolver, uri)
        }
    }
}

private fun Context.displayName(uri: Uri): String? = runCatching {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0)?.takeIf(String::isNotBlank) else null
    }
}.getOrNull()

/**
 * A cancelled HTTP read can still own the descriptor after the awaiting coroutine returns.
 * Only that writer may roll back a partial transfer. An existing nonempty file is never a target.
 */
private fun Context.writeOriginal(
    original: Original, document: Uri?, active: () -> Boolean,
    claimCommit: () -> Boolean, copy: (OutputStream) -> Unit,
): Pair<Uri, Long> {
    val uri = document ?: if (Build.VERSION.SDK_INT >= 29) createPending(original) else throw IOException()
    try {
        val fd = contentResolver.openFileDescriptor(uri, "rw") ?: throw IOException()
        val bytes = ParcelFileDescriptor.AutoCloseOutputStream(fd).use { output ->
            if (output.channel.size() != 0L) throw IOException()
            try {
                if (!active()) throw IOException()
                copy(output)
                output.flush()
                val total = output.channel.size()
                if (total > MAX_ORIGINAL) throw OriginalTooLarge()
                val sizeMismatch = !original.repackOpus && original.bytes > 0 && total != original.bytes
                if (!active() || total <= 0 || sizeMismatch || !claimCommit()) throw IOException()
                total
            } catch (error: Exception) {
                runCatching { output.channel.truncate(0) }
                throw error
            }
        }
        if (document == null && Build.VERSION.SDK_INT >= 29) {
            if (!active()) throw IOException()
            publish(uri)
        }
        return uri to bytes
    } catch (error: Exception) {
        if (document != null) removeEmptyDocument(document)
        else if (Build.VERSION.SDK_INT >= 29) {
            // Delete only the exact pending row created above, never published media.
            runCatching { contentResolver.delete(uri, Columns.IS_PENDING + " = 1", null) }
        }
        throw error
    }
}

/** The public Music folder and Android's create-document picker share one checked transfer. */
internal suspend fun Context.saveToDevice(
    original: Original, document: Uri?, enabled: () -> Boolean, transfer: OriginalTransfer,
    claimCommit: () -> Boolean = { true }, progress: (Long) -> Unit,
): SavedOriginal = withContext(Dispatchers.IO) {
    if (!original.track.downloadable || original.bytes == 0L || document != null && document.scheme != "content")
        throw IOException()
    if (original.bytes > MAX_ORIGINAL) throw OriginalTooLarge()
    val claimed = AtomicBoolean(false)
    var result: Pair<Uri, Long>? = null
    val active = { isActive && enabled() }
    try {
        if (!active()) throw IOException()
        transfer(original, { copy ->
            if (!claimed.compareAndSet(false, true)) throw IOException()
            result = writeOriginal(original, document, active, claimCommit, copy)
        }, progress)
    } finally {
        if (document != null && claimed.compareAndSet(false, true)) removeEmptyDocument(document)
    }
    val (uri, size) = result ?: throw IOException()
    val item = original.track.item
    val file = Media(uri.toString(), if (document == null) "store:external_primary:false" else uri.toString(),
        displayName(uri) ?: original.filename, if (document == null) MUSIC_DOWNLOADS else "",
        video = false, title = item.title, artist = item.artist, duration = item.duration,
        size = size, added = System.currentTimeMillis() / 1000, mime = original.type.mime)
    val audio = inspectStreams(file).firstOrNull { it.audio }
    SavedOriginal(file.copy(duration = audio?.durationMs?.takeIf { it > 0 } ?: file.duration), audio, document == null)
}
