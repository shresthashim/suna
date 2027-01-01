package com.suna.resolver

import android.app.Service
import android.content.Intent
import android.os.*
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.*

/** Loaded only when an enabled request actually needs yt-dlp. */
class ResolverService : Service() {
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    @Volatile private var resolving = false
    private val incoming = Messenger(Handler(Looper.getMainLooper()) { msg ->
        val reply = msg.replyTo ?: return@Handler true
        val operation = msg.data.getString("operation") ?: return@Handler true
        val input = msg.data.getString("input") ?: return@Handler true
        resolving = true
        worker.launch {
            val result = try {
                if (!Python.isStarted()) Python.start(AndroidPlatform(applicationContext))
                Python.getInstance().getModule("suna_resolver")
                    .callAttr("resolve", operation, input).toString().takeIf { it.length <= 120_000 }
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                null
            } finally {
                resolving = false
            }
            if (isActive) try {
                reply.send(Message.obtain().apply { data = Bundle().apply { putString("result", result) } })
            } catch (_: RemoteException) {
                // The caller closed the search or stopped playback.
            }
        }
        true
    })

    override fun onBind(intent: Intent): IBinder = incoming.binder

    override fun onDestroy() {
        worker.cancel()
        super.onDestroy()
        // Cancelling a coroutine alone can't interrupt Python's blocking socket. This private
        // process has no playback service or UI and never owns the destination file.
        if (resolving) android.os.Process.killProcess(android.os.Process.myPid())
    }
}
