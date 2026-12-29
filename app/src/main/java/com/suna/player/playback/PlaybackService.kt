package com.suna.player.playback

import android.app.PendingIntent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.suna.player.R
import com.suna.player.Suna
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val app get() = application as Suna
    private lateinit var session: MediaSession
    private lateinit var engine: Engine
    private lateinit var widget: Job

    override fun onCreate() {
        super.onCreate()
        val provider = DefaultMediaNotificationProvider.Builder(this).build()
        provider.setSmallIcon(R.drawable.suna_notification)
        setMediaNotificationProvider(provider)
        engine = Engine(app)
        session = MediaSession.Builder(this, engine.player).apply {
            packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
                setSessionActivity(PendingIntent.getActivity(this@PlaybackService, 90, intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            setCallback(object : MediaSession.Callback {
                override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                    if (controller.packageName != packageName && !controller.isTrusted) {
                        return MediaSession.ConnectionResult.reject()
                    }
                    // Controllers may transport the current library, never inject arbitrary URLs.
                    val commands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                        .remove(Player.COMMAND_SET_MEDIA_ITEM)
                        .remove(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS)
                        .apply {
                            // Android 11's Bluetooth stack can read a queue twice as it is
                            // cleared. Keep transport and current metadata, omit that mirror.
                            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.R &&
                                session.isMediaNotificationController(controller)) {
                                remove(Player.COMMAND_GET_TIMELINE)
                            }
                        }
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                        .setAvailablePlayerCommands(commands).build()
                }
            })
        }.build()
        // Apply the notification controller's policy even on service-only restarts.
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.R) addSession(session)
        app.engine.value = engine
        widget = app.widgets.watch()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        widget.cancel()
        app.engine.value = null
        session.release()
        engine.close()
        app.scope.launch { app.widgets.update() }
        super.onDestroy()
    }
}
