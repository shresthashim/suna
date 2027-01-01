package com.suna.player.online

import com.suna.player.data.*
import java.io.BufferedInputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import org.json.JSONObject

private val playlistTypes = listOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl")

/** Distinguish failure of one file from a refusal by the player for the entire recording. */
internal class AudioFileError(status: Int) : CatalogError(status)
internal class AudioFileChanged : IOException()

/** Share the same recording and address checks between Media3 and a listener's explicit Save. */
internal class YouTubeAudio(
    private val player: suspend (String) -> JSONObject,
    private val http: Http,
    private val ranges: AudioRanges? = null,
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
        val url = manifest ?: throw UnavailableMusic(MusicIssue.Service)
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
                // Keep normal direct saves to one media request. For AAC we verify the full,
                // unencrypted playlist on selection at Save, before touching the destination.
                val formats = if (recording.manifest == null) choices
                    else choices + DownloadFormat(OriginalType.Aac, -1L, 0)
                Original(track, best.type, best.bytes, best.bitrate, formats)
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
                suspend fun attempt(parallel: Boolean) {
                    val file = recording(id).files.firstOrNull { it.format.type == original.type }
                        ?: throw AudioFileChanged()
                    transfer(file, original, parallel, progress) { copy ->
                        if (!writing.compareAndSet(false, true)) throw IOException()
                        destination(copy)
                    }
                }
                try {
                    // Some hosts decline a full request after receiving ranges. Start with
                    // one ordinary GET unless the listener opted in for this specific save.
                    attempt(parallel = original.parallel)
                } catch (error: IOException) {
                    // Retry at most once, with the same recording and format. Never replay a write.
                    currentCoroutineContext().ensureActive()
                    if (writing.get() || !enabled()) throw error
                    when {
                        error is RangeUnavailable -> Unit
                        error is CatalogError && error.status in 500..599 -> delay(350)
                        else -> throw error
                    }
                    progress(0)
                    attempt(parallel = false)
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
                        writer.finish(list.durationMs)
                    }
                }
            }
            else -> throw DownloadUnavailable()
        }
    }

    private suspend fun transfer(
        file: AudioFile, original: Original, parallel: Boolean, progress: (Long) -> Unit,
        destination: (write: (OutputStream) -> Unit) -> Unit,
    ) {
        val expected = file.format.bytes.takeIf { it > 0 } ?: original.bytes
        if (original.bytes > 0 && original.bytes != expected) throw AudioFileChanged()
        if (expected > MAX_ORIGINAL) throw OriginalTooLarge()

        fun write(input: BufferedInputStream, total: Long, active: () -> Boolean, report: (Long) -> Unit) {
            if (!original.repackOpus) input.checkContainer(OriginalType.M4a)
            if (!active()) throw IOException()
            destination { output ->
                if (original.repackOpus) {
                    saveOpus(AudioInput(input, total, active, report), output, original.track.item)
                } else copyOriginal(input, output, total, active, report)
            }
        }
        if (parallel && ranges != null) {
            val parent = currentCoroutineContext().job
            val saved = ranges.transfer(http, file, progress) { input ->
                write(input, expected, { parent.isActive && enabled() }) {}
            }
            if (saved) return
        }
        currentCoroutineContext().ensureActive()
        if (!enabled()) throw IOException()
        http.request(file.address) { request, active ->
            request.setRequestProperty("Accept-Encoding", "identity")
            val status = request.responseCode
            if (status != 200) throw AudioFileError(status)
            if (!request.matchesAudio(original.type)) throw DownloadUnavailable()
            val size = request.contentLengthLong
            if (size > MAX_ORIGINAL) throw OriginalTooLarge()
            if (size == 0L || size > 0 && expected > 0 && size != expected) throw AudioFileChanged()
            val total = if (size > 0) size else expected
            request.inputStream.buffered().use { write(it, total, active, progress) }
        }
    }
}
