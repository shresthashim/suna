package com.suna.player.online

import android.annotation.SuppressLint
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption.*
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*

internal class RangeUnavailable : IOException()

internal const val MIN_RANGE_BYTES = 256 * 1024L

/** Fetch two halves of one immutable recording. Never expose either part to a document provider. */
internal class AudioRanges(
    private val minimumBytes: Long = MIN_RANGE_BYTES,
    private val directory: () -> File,
) {
    suspend fun transfer(
        http: Http, file: AudioFile, progress: (Long) -> Unit, consume: (BufferedInputStream) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        val total = file.format.bytes
        if (total !in minimumBytes..MAX_ORIGINAL) return@withContext false
        val channel = scratch(total) ?: return@withContext false
        channel.use {
            val meter = RangeProgress(total, progress)
            try {
                val mid = total / 2
                val versions = coroutineScope {
                    val first = async { part(http, file, 0 until mid, channel, meter) }
                    val second = async { part(http, file, mid until total, channel, meter) }
                    awaitAll(first, second)
                }
                if (versions[0] != versions[1] || channel.size() != total) throw RangeUnavailable()
            } catch (error: CatalogError) {
                throw error
            } catch (_: IOException) {
                // The only retry is a fresh, complete request before opening the destination.
                throw RangeUnavailable()
            } finally {
                meter.stop()
            }
            ensureActive()
            // Positional writes leave the channel's read cursor at zero. Opus must see one WebM stream.
            Channels.newInputStream(channel).buffered().use(consume)
            progress(total)
        }
        true
    }

    // This optimization may only use already free space. Do not evict other apps' caches
    // with StorageManager.allocateBytes when the single-request path needs no staging file.
    @SuppressLint("UsableSpace")
    private fun scratch(total: Long): FileChannel? = try {
        val cache = directory()
        if (cache.usableSpace < 2 * total + 16 * 1024 * 1024) null
        else FileChannel.open(cache.resolve("suna-${UUID.randomUUID()}.part").toPath(),
            CREATE_NEW, READ, WRITE, DELETE_ON_CLOSE)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    }

    private suspend fun part(
        http: Http, file: AudioFile, range: LongRange, channel: FileChannel, meter: RangeProgress,
    ): Version = http.request(file.address) { request, active ->
        val bounds = "${range.first}-${range.last}"
        val length = range.last - range.first + 1
        request.setRequestProperty("Accept-Encoding", "identity")
        request.setRequestProperty("Range", "bytes=$bounds")
        when (val status = request.responseCode) {
            206 -> Unit
            // A media URL can expire or refuse partial GETs. Recheck public availability
            // before trying a single full GET. A denial from the player or full GET is final.
            200, 400, 403, 416 -> throw RangeUnavailable()
            else -> throw AudioFileError(status)
        }
        val size = request.contentLengthLong
        if (request.getHeaderField("Content-Range") != "bytes $bounds/${file.format.bytes}" ||
            size != -1L && size != length || !request.matchesAudio(file.format.type)) throw RangeUnavailable()
        val version = request.version()
        request.inputStream.use { input ->
            val buffer = ByteBuffer.allocate(32 * 1024)
            var offset = range.first
            while (offset <= range.last) {
                if (!active()) throw IOException()
                val count = input.read(buffer.array(), 0, minOf(buffer.capacity().toLong(), range.last - offset + 1).toInt())
                if (count <= 0 || !active()) throw IOException()
                buffer.clear()
                buffer.limit(count)
                while (buffer.hasRemaining()) {
                    val written = channel.write(buffer, offset)
                    if (written <= 0) throw IOException()
                    offset += written
                }
                meter.advance(count)
            }
            if (!active() || input.read() != -1) throw IOException()
        }
        version
    }
}

// RFC 9110 §§8.8 and 15.3.7.3. Compare strong entity tags, or conservatively require an
// older Last-Modified value on both responses when a media host omits entity tags.
private data class Version(val mime: String, val tag: String?, val modified: Long)

private fun HttpsURLConnection.version(): Version {
    val tag = getHeaderField("ETag")
    if (tag != null) {
        if (tag.length < 2 || tag.first() != '"' || tag.last() != '"' ||
            tag.substring(1, tag.lastIndex).any { it == '"' || it <= ' ' || it.code == 127 }) throw RangeUnavailable()
    } else if (lastModified <= 0 || date - lastModified < 60_000L) throw RangeUnavailable()
    return Version(contentType.substringBefore(';').trim().lowercase(), tag, lastModified)
}

internal fun HttpsURLConnection.matchesAudio(type: OriginalType): Boolean {
    val encoding = contentEncoding
    if (encoding != null && !encoding.equals("identity", ignoreCase = true)) return false
    val mime = contentType?.substringBefore(';')?.trim()?.lowercase()
    return if (type == OriginalType.Opus) mime == "audio/webm" else audioType(mime) == OriginalType.M4a
}

/** One progress stream for both workers. Ignore a late worker after cancellation or fallback. */
private class RangeProgress(private val total: Long, private val progress: (Long) -> Unit) {
    private var done = 0L
    private var last = 0L
    private var stopped = false

    @Synchronized fun advance(count: Int) {
        if (stopped) return
        done += count
        val now = System.nanoTime()
        if (done < total && (last == 0L || now - last >= 160_000_000L)) {
            last = now
            progress(done)
        }
    }

    @Synchronized fun stop() {
        stopped = true
    }
}
