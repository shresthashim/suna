package com.suna.player.downloads

import android.content.Context
import android.util.AtomicFile
import com.suna.player.data.*
import com.suna.player.online.OriginalType
import java.io.*

/** Enough to ask the provider for a new offer. Never serialize addresses, grants, or local library data. */
internal data class PendingSong(
    val item: Item,
    val format: OriginalType?,
    val fast: Boolean,
    val addedAt: Long = System.currentTimeMillis(),
) {
    init { require(item.online) }
}

internal const val QUEUE_LIMIT = 50
private const val VERSION = 1

internal fun encodePending(songs: List<PendingSong>): ByteArray {
    require(songs.size <= QUEUE_LIMIT)
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { out ->
        out.writeInt(VERSION)
        out.writeInt(songs.size)
        for (song in songs) {
            out.writeUTF(song.item.uri)
            out.writeLong(song.addedAt)
            val keepLabels = song.item.provider == Provider.YouTube && song.addedAt > 0 &&
                System.currentTimeMillis() - song.addedAt in 0 until TITLE_LIFETIME_MS
            out.writeUTF(if (keepLabels) song.item.title.take(200) else "")
            out.writeUTF(if (keepLabels) song.item.artist.take(200) else "")
            out.writeUTF(song.format?.name.orEmpty())
            out.writeBoolean(song.fast)
        }
    }
    return bytes.toByteArray()
}

internal fun decodePending(bytes: ByteArray, now: Long = System.currentTimeMillis()): List<PendingSong> = runCatching {
    require(bytes.size <= 96 * 1024)
    DataInputStream(bytes.inputStream()).use { input ->
        require(input.readInt() == VERSION)
        val count = input.readInt()
        require(count in 0..QUEUE_LIMIT)
        List(count) {
            val media = requireNotNull(streamBookmark(input.readUTF()))
            val addedAt = input.readLong()
            val title = input.readUTF()
            val artist = input.readUTF()
            require(title.length <= 200 && artist.length <= 200)
            val format = input.readUTF().takeIf { it.isNotEmpty() }?.let(OriginalType::valueOf)
            val fresh = addedAt > 0 && now - addedAt in 0 until TITLE_LIFETIME_MS
            val labels = if (fresh && title.isNotBlank() && media.source != AUDIUS)
                media.copy(title = title, artist = artist) else media
            PendingSong(Item(labels), format, input.readBoolean(), addedAt)
        }.also { require(input.read() == -1) }.distinctBy { it.item.uri }
    }
}.getOrDefault(emptyList())

/** Called from a single IO writer. Interrupted Music saves always reopen paused. */
internal class DownloadJournal(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "pending-downloads"))

    fun read(): List<PendingSong> = try {
        file.openRead().use { input ->
            if (input.channel.size() in 1..96 * 1024L) decodePending(input.readBytes()) else emptyList()
        }
    } catch (_: IOException) {
        emptyList()
    }

    fun write(songs: List<PendingSong>) {
        if (songs.isEmpty()) return file.delete()
        val stream = file.startWrite()
        try {
            stream.write(encodePending(songs))
            file.finishWrite(stream)
        } catch (error: IOException) {
            file.failWrite(stream)
            throw error
        }
    }
}
