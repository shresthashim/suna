package com.suna.player.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import com.suna.player.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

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

fun Model.readDocument(uri: Uri, action: FileAction) {
    if (action == FileAction.Cover) return useDocument(uri, action)
    val item = current
    val entries = library.items
    catalog.task("Couldn't open that file. Check its format and size.") {
        val resolver = app.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Imported"
        when (action) {
            FileAction.Import -> {
                val matches = parsePlaylist(boundedText(uri, 4_194_304), entries)
                if (matches.isEmpty()) return@task catalog.report("No matches in the current library")
                val mix = catalog.create(name.substringBeforeLast('.'), matches.map(Item::uri))
                withContext(Dispatchers.Main) {
                    go(Page.Collection, "Playlist", mix.id)
                    catalog.report("Imported " + matches.size + " matching files")
                }
            }
            FileAction.Restore -> {
                val backup = boundedText(uri, 16_777_216)
                withContext(Dispatchers.Main) {
                    request = Request("Restore library?", "This replaces saved details on matching files and adds new playlists. The original media stays untouched.",
                        button = "Restore") {
                        catalog.task("Invalid backup. No changes made.") {
                            val result = catalog.restore(backup)
                            catalog.report("Restored " + result.media + " items and " + result.playlists +
                                " playlists · " + result.missing + " unmatched")
                        }
                    }
                }
            }
            FileAction.Lyrics -> if (item != null) {
                val lyrics = boundedText(uri, 524288)
                require(lyrics.isNotBlank())
                fun save() {
                    catalog.task { dao.save(Sidecar(item.uri, lyrics)) }
                }
                if (dao.lyrics(item.uri) == null) save()
                else withContext(Dispatchers.Main) {
                    request = Request("Replace lyrics?", "Only the lyrics saved in Suna will change.",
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
                    if (item?.uri == current?.uri) {
                        set(Pref.subtitles, true)
                        engine?.subtitles(sub)
                    }
                }
            }
            else -> error("Unexpected input type")
        }
    }
}

fun Model.writeDocument(uri: Uri, action: FileAction) {
    val mix = pickedMix
    catalog.task("Couldn't save this file") {
        val data = if (action == FileAction.Backup) catalog.backup() else m3u(playlistItems(checkNotNull(mix).id))
        val bytes = data.toByteArray()
        require(bytes.size <= if (action == FileAction.Backup) 16_777_216 else 4_194_304)
        checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        catalog.report(if (action == FileAction.Backup) "Library backup saved" else "Playlist exported")
    }
}
