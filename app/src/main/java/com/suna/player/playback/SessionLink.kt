package com.suna.player.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Binding keeps the service available for UI controls. MediaSessionService owns its playing lifetime. */
class SessionLink(context: Context) : AutoCloseable {
    private val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val future = MediaController.Builder(context.applicationContext, token).buildAsync()

    override fun close() {
        MediaController.releaseFuture(future)
    }
}
