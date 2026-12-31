package com.suna.player.online

import com.suna.player.data.youtubeId
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.coroutines.*

private val playlistTypes = listOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl")
private val segmentTypes = listOf("application/octet-stream", "audio/aac", "audio/mpeg", "video/mp2t")

/** Called from Media3 loader threads. Keep only a few short-lived manifests, never audio on disk. */
internal class MusicPlayback(
    private val api: MusicApi, private val http: Http, private val enabled: () -> Boolean,
) {
    private class Cached(val playlist: AudioPlaylist, val expires: Long)
    private val lists = LinkedHashMap<String, Cached>(4, 0.75f, true)
    private var generation = 0L
    private val loads = mutableSetOf<Job>()

    @Synchronized
    fun clear() {
        generation++
        lists.clear()
        loads.toList().forEach { it.cancel() }
    }

    fun read(key: String): ByteArray {
        val part = segmentFrom(key)
        val id = part?.id ?: youtubeId(key) ?: throw UnavailableMusic()
        if (!enabled()) throw IOException("Online music is off")
        try {
            return runBlocking {
                val request = coroutineContext.job
                val epoch = synchronized(this@MusicPlayback) {
                    loads.add(request)
                    generation
                }
                try {
                    withTimeout(if (part == null) 26_000L else 16_000L) {
                        val playlist = playlist(id, epoch)
                        if (part == null) return@withTimeout playlist.text
                        val url = playlist.segments.getOrNull(part.index) ?: throw UnavailableMusic()
                        try {
                            http.bytes(url, 1_500_000, segmentTypes)
                        } catch (failure: CatalogError) {
                            // Expired addresses must not survive a manual retry.
                            synchronized(this@MusicPlayback) {
                                if (lists[id]?.playlist === playlist) lists.remove(id)
                            }
                            throw failure
                        }
                    }
                } finally {
                    synchronized(this@MusicPlayback) { loads.remove(request) }
                }
            }
        } catch (_: InterruptedException) {
            throw InterruptedIOException()
        } catch (error: UnavailableMusic) {
            throw error
        } catch (failure: CatalogError) {
            if (failure.status in setOf(401, 403, 429)) throw UnavailableMusic(MusicIssue.Service)
            throw IOException("Couldn't load online audio")
        } catch (_: CancellationException) {
            throw InterruptedIOException()
        } catch (_: Exception) {
            // Do not expose temporary addresses or viewer-specific parameters in error logs.
            throw IOException("Couldn't load online audio")
        }
    }

    private suspend fun playlist(id: String, epoch: Long): AudioPlaylist {
        synchronized(this) {
            if (generation != epoch || !enabled()) throw InterruptedIOException()
            lists[id]?.takeIf { it.expires > System.nanoTime() }?.let { return it.playlist }
        }
        val info = api.player(id)
        checkPlayability(info.optJSONObject("playabilityStatus")?.optString("status"))
        val details = info.optJSONObject("videoDetails") ?: throw UnavailableMusic(MusicIssue.Service)
        if (details.optString("videoId") != id || details.optBoolean("isLive") || details.optBoolean("isPrivate"))
            throw UnavailableMusic()
        val streams = info.optJSONObject("streamingData") ?: throw UnavailableMusic()
        val master = mediaAddress(streams.optString("hlsManifestUrl"), true)
        val audio = audioVariant(http.bytes(master, 500_000, playlistTypes).toString(Charsets.UTF_8))
        val playlist = audioPlaylist(id, http.bytes(audio, 3_500_000, playlistTypes).toString(Charsets.UTF_8),
            details.optLong("lengthSeconds"))
        val ttl = (streams.optLong("expiresInSeconds", 1800) - 90).coerceIn(0L, 3600L)
        synchronized(this) {
            if (generation != epoch || !enabled()) throw InterruptedIOException()
            lists[id] = Cached(playlist, System.nanoTime() + ttl * 1_000_000_000L)
            if (lists.size > 3) lists.remove(lists.keys.first())
        }
        return playlist
    }
}
