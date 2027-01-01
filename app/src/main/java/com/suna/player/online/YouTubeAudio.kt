package com.suna.player.online

import com.suna.player.data.*
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import org.json.JSONObject

private val playlistTypes = listOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl")

/** Share the same recording and address checks between Media3 and a listener's explicit Save. */
internal class YouTubeAudio(
    private val player: suspend (String) -> JSONObject,
    private val http: Http,
    private val enabled: () -> Boolean,
) {
    private suspend fun recording(id: String): Recording {
        require(videoIdPattern.matches(id))
        if (!enabled()) throw CatalogError(403)
        val response = player(id)
        currentCoroutineContext().ensureActive()
        if (!enabled()) throw CatalogError(403)
        return playerRecording(id, response)
    }

    private suspend fun Recording.audio(id: String): AudioPlaylist {
        val url = manifest?.let { mediaAddress(it, true) } ?: throw UnavailableMusic(MusicIssue.Service)
        val variant = audioVariant(http.bytes(url, 500_000, playlistTypes).toString(Charsets.UTF_8))
        val body = http.bytes(variant, 3_500_000, playlistTypes).toString(Charsets.UTF_8)
        return audioPlaylist(id, body, track.item.duration / 1000)
    }

    suspend fun playlist(id: String): Pair<AudioPlaylist, Long> = recording(id).let { it.audio(id) to it.ttl }

    suspend fun inspect(uri: String): Original {
        val id = youtubeId(uri) ?: throw DownloadUnavailable()
        return recording(id).let { recording ->
            val track = recording.track.copy(downloadable = true)
            val choices = recording.files.map { it.format }.filter { it.bytes <= MAX_ORIGINAL }
            if (recording.files.isNotEmpty()) {
                val best = choices.firstOrNull() ?: throw OriginalTooLarge()
                Original(track, best.type, best.bytes, best.bitrate, choices)
            } else {
                // Confirm an audio-only VOD before asking the user for a destination.
                recording.audio(id)
                Original(track, OriginalType.Aac, -1L)
            }
        }
    }

    suspend fun save(
        original: Original,
        destination: (write: (OutputStream) -> Unit) -> Unit,
        progress: (Long) -> Unit,
    ) {
        val id = youtubeId(original.track.item.uri) ?: throw DownloadUnavailable()
        // No expiring URLs survive the confirmation dialog or the system document picker.
        when (original.type) {
            OriginalType.M4a, OriginalType.Opus -> {
                val writing = AtomicBoolean()
                suspend fun attempt() {
                    val file = recording(id).files.firstOrNull { it.format.type == original.type }
                        ?: throw DownloadUnavailable()
                    transfer(file, original, progress) { copy ->
                        if (!writing.compareAndSet(false, true)) throw IOException()
                        destination(copy)
                    }
                }
                try {
                    attempt()
                } catch (error: CatalogError) {
                    // A temporary server failure may be retried once using the same ID and format.
                    // Never repeat a write or a request after the user has opted out.
                    if (error.status !in 500..599 || writing.get() || !enabled()) throw error
                    delay(350)
                    attempt()
                }
            }
            OriginalType.Aac -> {
                val list = playlist(id).first
                val parent = currentCoroutineContext().job
                // The storage owner keeps the descriptor open only during this synchronous IO callback.
                // Parent cancellation still disconnects a blocked HTTPS read immediately.
                destination { output ->
                    runBlocking(parent) {
                        val writer = AdtsWriter(output)
                        for (address in list.segments) {
                            val bytes = http.audioPart(address)
                            ensureActive()
                            if (!enabled()) throw IOException()
                            progress(writer.append(bytes))
                        }
                    }
                }
            }
            else -> throw DownloadUnavailable()
        }
    }

    private suspend fun transfer(
        file: AudioFile, original: Original, progress: (Long) -> Unit,
        destination: (write: (OutputStream) -> Unit) -> Unit,
    ) {
        val expected = file.format.bytes.takeIf { it > 0 } ?: original.bytes
        if (original.bytes > 0 && original.bytes != expected) throw DownloadUnavailable()
        http.request(file.address) { request, active ->
            request.setRequestProperty("Accept-Encoding", "identity")
            if (request.responseCode != 200) throw CatalogError(request.responseCode)
            val mime = request.contentType?.substringBefore(';')?.trim()?.lowercase()
            if (original.repackOpus) {
                if (mime != "audio/webm") throw DownloadUnavailable()
            } else if (audioType(mime) != OriginalType.M4a) throw DownloadUnavailable()
            val size = request.contentLengthLong
            if (size > MAX_ORIGINAL) throw OriginalTooLarge()
            if (size == 0L || size > 0 && expected > 0 && size != expected) throw DownloadUnavailable()
            val total = if (size > 0) size else expected
            request.inputStream.buffered().use { input ->
                if (!original.repackOpus) input.checkContainer(OriginalType.M4a)
                if (!active()) throw IOException()
                destination { output ->
                    if (original.repackOpus) {
                        saveOpus(AudioInput(input, total, active, progress), output, original.track.item)
                    } else copyOriginal(input, output, total, active, progress)
                }
            }
        }
    }
}
