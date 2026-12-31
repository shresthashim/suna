package com.suna.player.playback

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.suna.player.online.UnavailableMusic
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.suna.player.Suna
import com.suna.player.data.streamEndpoint
import java.io.IOException

// All reads pass this gate, including seeks and playlist transitions. Playlists, subtitles,
// backups and session clients cannot turn an arbitrary URL into a network request.
@OptIn(UnstableApi::class)
internal fun resolveSource(spec: DataSpec, enabled: Boolean): DataSpec {
    if (spec.uri.scheme == "content") return spec
    val endpoint = streamEndpoint(spec.uri.toString(), enabled) ?: throw IOException("Source unavailable")
    return spec.withUri(endpoint.toUri())
}

@OptIn(UnstableApi::class)
internal fun playbackSources(app: Suna): DefaultMediaSourceFactory {
    val http = DefaultHttpDataSource.Factory()
        .setUserAgent("Suna/Android")
        .setAllowCrossProtocolRedirects(false)
        .setConnectTimeoutMs(10_000)
        .setReadTimeoutMs(15_000)
    val data = DefaultDataSource.Factory(app, http)
    val ordinary = ResolvingDataSource.Factory(data) { spec -> resolveSource(spec, app.onlineEnabled) }
    return DefaultMediaSourceFactory(DataSource.Factory {
        SunaDataSource(ordinary.createDataSource(), ByteArrayDataSource { uri ->
            app.music.playback.read(uri.toString())
        })
    }).setLoadErrorHandlingPolicy(object : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            // A rejected request needs a listener decision. Repeating it on the loader cannot help.
            if (generateSequence<Throwable>(info.exception) { it.cause }.any { it is UnavailableMusic })
                return C.TIME_UNSET
            return super.getRetryDelayMsFor(info)
        }
    })
}

/** Route only internal public recording IDs and numbered HLS segments to the music resolver. */
@OptIn(UnstableApi::class)
private class SunaDataSource(private val ordinary: DataSource, private val music: DataSource) : DataSource {
    private var current: DataSource? = null

    override fun addTransferListener(listener: TransferListener) {
        ordinary.addTransferListener(listener)
        music.addTransferListener(listener)
    }

    override fun open(dataSpec: DataSpec): Long {
        check(current == null)
        val next = when (dataSpec.uri.scheme) {
            "youtube", "sunapart" -> music
            else -> ordinary
        }
        current = next
        return next.open(dataSpec)
    }

    override fun getUri() = current?.uri
    override fun getResponseHeaders() = current?.responseHeaders.orEmpty()

    override fun read(buffer: ByteArray, offset: Int, length: Int) =
        checkNotNull(current).read(buffer, offset, length)

    override fun close() {
        val previous = current
        current = null
        previous?.close()
    }
}
