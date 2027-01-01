package com.suna.player.online

import com.suna.player.data.*
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.*
import org.json.JSONObject

private val playlistTypes = listOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl")

/** Share the same recording and address checks between Media3 and a listener's explicit Save. */
internal class YouTubeAudio(
    private val player: suspend (String) -> JSONObject,
    private val fallback: suspend (String) -> String?,
    private val http: Http,
    private val enabled: () -> Boolean,
) {
    private suspend fun <T : Any> resolve(id: String, use: suspend (Recording) -> T): T {
        require(videoIdPattern.matches(id))
        if (!enabled()) throw CatalogError(403)
        return withMusicFallback(
            primary = { use(playerRecording(id, player(id))) },
            fallback = {
                if (enabled()) fallback(id)?.let { use(backupRecording(id, it)) } else null
            },
        )
    }

    private suspend fun Recording.audio(id: String): AudioPlaylist {
        val url = manifest?.let { mediaAddress(it, true) } ?: throw UnavailableMusic(MusicIssue.Service)
        val variant = if (master) audioVariant(http.bytes(url, 500_000, playlistTypes).toString(Charsets.UTF_8)) else url
        val body = http.bytes(variant, 3_500_000, playlistTypes).toString(Charsets.UTF_8)
        return audioPlaylist(id, body, track.item.duration / 1000)
    }

    suspend fun playlist(id: String): Pair<AudioPlaylist, Long> = resolve(id) { it.audio(id) to it.ttl }

    suspend fun inspect(uri: String): Original {
        val id = youtubeId(uri) ?: throw DownloadUnavailable()
        return resolve(id) { recording ->
            val track = recording.track.copy(downloadable = true)
            val file = recording.file
            if (file != null) {
                if (file.bytes > MAX_ORIGINAL) throw OriginalTooLarge()
                Original(track, OriginalType.M4a, file.bytes, file.bitrate)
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
            OriginalType.M4a -> {
                val file = resolve(id) { it.file ?: throw UnavailableMusic(MusicIssue.Service) }
                if (original.bytes > 0 && file.bytes > 0 && original.bytes != file.bytes) throw DownloadUnavailable()
                http.request(file.address) { request, active ->
                    request.setRequestProperty("Accept-Encoding", "identity")
                    if (request.responseCode != 200) throw CatalogError(request.responseCode)
                    if (audioType(request.contentType) != OriginalType.M4a) throw DownloadUnavailable()
                    val size = request.contentLengthLong
                    if (size > MAX_ORIGINAL) throw OriginalTooLarge()
                    val expected = if (file.bytes > 0) file.bytes else original.bytes
                    if (size == 0L || size > 0 && expected > 0 && size != expected) throw DownloadUnavailable()
                    request.inputStream.buffered().use { input ->
                        input.checkContainer(OriginalType.M4a)
                        if (!active()) throw IOException()
                        destination { out -> copyOriginal(input, out, if (size > 0) size else expected, active, progress) }
                    }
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
}
