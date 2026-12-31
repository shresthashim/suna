package com.suna.player.playback

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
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
    return DefaultMediaSourceFactory(ResolvingDataSource.Factory(data) { spec ->
        resolveSource(spec, app.onlineEnabled)
    })
}
