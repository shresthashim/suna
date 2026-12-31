package com.suna.player.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import com.suna.player.R
import com.suna.player.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

internal data class FileRequest(val action: FileAction, val id: String = "", val name: String = "")

/** Persist only the target that left the activity. Recomposition cannot launch another picker. */
internal class DocumentPicker(private val state: SavedStateHandle) {
    var pending by mutableStateOf<FileRequest?>(null)
        private set

    fun request(action: FileAction, media: String?, mix: Mix?) {
        pending = when (action) {
            FileAction.Lyrics, FileAction.Subtitle -> FileRequest(action, media ?: return)
            FileAction.Cover, FileAction.Export -> FileRequest(action, mix?.id ?: return, mix.name)
            else -> FileRequest(action)
        }
    }

    fun original(file: com.suna.player.online.Original) {
        pending = FileRequest(FileAction.Original, file.track.item.uri, file.filename)
    }

    fun started(request: FileRequest) {
        state["picker"] = arrayOf(request.action.name, request.id, if (request.action == FileAction.Original) "" else request.name)
        pending = null
    }

    fun finish(): FileRequest? {
        val (action, id, name) = state.remove<Array<String>>("picker") ?: return null
        return FileRequest(FileAction.valueOf(action), id, name)
    }
}

internal fun Model.documentResult(uri: Uri?) {
    val target = picker.finish() ?: return
    if (target.action == FileAction.Original) return download.save(target.id, uri)
    if (uri == null) return
    if (uri.scheme != "content") return catalog.report("Choose a file on this device")
    when (target.action) {
        FileAction.Folder -> catalog.task("Couldn't open this folder") {
            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            app.settings.set(Pref.folders, app.settings.read()[Pref.folders] + uri.toString())
            app.settings.set(Pref.welcomed, true)
            catalog.indexer.scan(app.settings.read(), force = true)
        }
        FileAction.Cover -> catalog.task("Couldn't set playlist artwork") { catalog.setCover(target.id, uri) }
        FileAction.Backup, FileAction.Export -> writeDocument(uri, target)
        else -> readDocument(uri, target)
    }
}

private fun Model.boundedText(uri: Uri, limit: Int): String {
    val content = ByteArrayOutputStream()
    checkNotNull(app.contentResolver.openInputStream(uri)).use { stream ->
        val buffer = ByteArray(8192)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(content.size() + n <= limit)
            content.write(buffer, 0, n)
        }
    }
    return content.toString("UTF-8").removePrefix("\uFEFF")
}

private fun Model.readDocument(uri: Uri, target: FileRequest) {
    val action = target.action
    catalog.task("Couldn't open that file. Check its format and size.") {
        val resolver = app.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Imported"
        when (action) {
            FileAction.Import -> {
                val matches = parsePlaylist(boundedText(uri, 4_194_304), catalog.snapshot().items)
                if (matches.isEmpty()) return@task catalog.report("No matches in the current library")
                val mix = catalog.create(name.substringBeforeLast('.'), matches.map(Item::uri))
                withContext(Dispatchers.Main) {
                    go(Page.Collection, "Playlist", mix.id)
                    catalog.report("Imported " + app.resources.getQuantityString(R.plurals.imported, matches.size, matches.size))
                }
            }
            FileAction.Restore -> {
                val backup = boundedText(uri, MAX_BACKUP_BYTES)
                withContext(Dispatchers.Main) {
                    request = Request("Restore library?", "Update matching files in Suna and add playlists. Keep the higher listening total for each day. Media files stay untouched.",
                        button = "Restore") {
                        catalog.task("Invalid backup. No changes made.") {
                            val result = catalog.restore(backup)
                            val media = app.resources.getQuantityString(R.plurals.items, result.media, result.media)
                            val mixes = app.resources.getQuantityString(R.plurals.playlists, result.playlists, result.playlists)
                            catalog.report("Restored $media and $mixes · " + result.missing + " unmatched")
                        }
                    }
                }
            }
            FileAction.Lyrics -> {
                val item = catalog.snapshot().byId[target.id] ?: return@task catalog.report("This file is no longer available")
                val lyrics = boundedText(uri, 524288)
                require(lyrics.isNotBlank())
                fun save() {
                    catalog.task {
                        dao.save(Sidecar(item.uri, lyrics))
                        catalog.report("Lyrics saved for " + item.title)
                    }
                }
                if (dao.lyrics(item.uri) == null) save()
                else withContext(Dispatchers.Main) {
                    request = Request("Replace lyrics?", "Replace the lyrics saved in Suna for “" + item.title + "”?",
                        button = "Replace") { save() }
                }
            }
            FileAction.Subtitle -> {
                val mime = when (name.substringAfterLast('.').lowercase()) {
                    "srt" -> MimeTypes.APPLICATION_SUBRIP
                    "vtt" -> MimeTypes.TEXT_VTT
                    "ssa", "ass" -> MimeTypes.TEXT_SSA
                    else -> return@task catalog.report("Choose SRT, VTT, SSA or ASS")
                }
                val sub = MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(mime).setLabel(name)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
                withContext(Dispatchers.Main) {
                    val player = engine
                    if (target.id == current?.uri && player != null) {
                        set(Pref.subtitles, true)
                        player.subtitles(sub)
                    } else catalog.report("Playback changed. Open the original video to add subtitles.")
                }
            }
            else -> error("Unexpected input type")
        }
    }
}

private fun Model.writeDocument(uri: Uri, target: FileRequest) {
    val action = target.action
    catalog.task("Couldn't save this file") {
        val bytes = if (action == FileAction.Backup) catalog.backup() else {
            val byId = catalog.snapshot().byId
            val mix = checkNotNull(dao.mix(target.id))
            m3u(dao.members(mix.id).mapNotNull { byId[it.uri] }).toByteArray().also { require(it.size <= 4_194_304) }
        }
        checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        catalog.report(if (action == FileAction.Backup) "Library backup saved" else "Playlist exported")
    }
}
