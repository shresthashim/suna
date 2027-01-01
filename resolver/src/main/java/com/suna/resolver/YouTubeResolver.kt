package com.suna.resolver

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A last resort for a failed online request. The app owns all file writes, playback and caching.
 * Only the public ID or explicit online query crosses the private service boundary.
 */
class YouTubeResolver(context: Context, private val enabled: () -> Boolean) {
    private val app = context.applicationContext
    private val serial = Mutex()
    private val jobs = mutableSetOf<Job>()

    fun clear() {
        synchronized(jobs) { jobs.toList() }.forEach { it.cancel() }
    }

    suspend fun audio(id: String): String? {
        require(Regex("[a-zA-Z0-9_-]{11}").matches(id))
        return request("audio", id)
    }

    suspend fun search(query: String): String? {
        require(query.length in 1..120 && query.isNotBlank() && query.none(Char::isISOControl))
        return request("search", query)
    }

    /** Smoke check the installed runtime with no remote request. */
    suspend fun version(): String? = request("version", "")

    private suspend fun request(operation: String, input: String): String? = withTimeoutOrNull(19_000) {
        val job = coroutineContext.job
        synchronized(jobs) {
            if (!enabled()) return@withTimeoutOrNull null
            jobs.add(job)
        }
        try {
            serial.withLock {
                withContext(Dispatchers.Main.immediate) {
                    if (!enabled()) return@withContext null
                    val response = CompletableDeferred<String?>()
                    val replies = Messenger(Handler(Looper.getMainLooper()) { msg ->
                        response.complete(msg.data.getString("result")?.takeIf { enabled() && it.isNotEmpty() })
                        true
                    })
                    val connection = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                            if (!response.isActive || !job.isActive || !enabled()) {
                                response.complete(null)
                                return
                            }
                            val message = Message.obtain().apply {
                                replyTo = replies
                                data = Bundle().apply {
                                    putString("operation", operation)
                                    putString("input", input)
                                }
                            }
                            try {
                                Messenger(binder).send(message)
                            } catch (_: RemoteException) {
                                response.complete(null)
                            }
                        }

                        override fun onServiceDisconnected(name: ComponentName) { response.complete(null) }
                        override fun onBindingDied(name: ComponentName) { response.complete(null) }
                        override fun onNullBinding(name: ComponentName) { response.complete(null) }
                    }
                    try {
                        val intent = Intent(app, ResolverService::class.java)
                        if (app.bindService(intent, connection, Context.BIND_AUTO_CREATE)) response.await() else null
                    } finally {
                        response.cancel()
                        app.unbindService(connection)
                    }
                }
            }
        } finally {
            synchronized(jobs) { jobs.remove(job) }
        }
    }
}
