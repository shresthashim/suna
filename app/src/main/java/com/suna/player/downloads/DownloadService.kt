package com.suna.player.downloads

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import com.suna.player.MainActivity
import com.suna.player.R
import com.suna.player.Suna
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Started only by a listener's Save or Restart. Never starts at boot or owns an audio session. */
class DownloadService : Service() {
    private val queue get() = (application as Suna).downloads
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val notifications by lazy { checkNotNull(getSystemService(NotificationManager::class.java)) }
    private var worker: Job? = null
    private var lastStart = 0

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Downloads",
            NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        if (intent?.action == CANCEL) {
            val id = intent.getLongExtra("id", -1)
            if (queue.entries.value.any { it.id == id && it.active }) queue.cancel(id)
            if (worker == null) stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (worker?.isActive == true) return START_NOT_STICKY
        val initial = notification(queue.entries.value)
        try {
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(ID, initial)
        } catch (_: RuntimeException) {
            queue.stop("Android stopped background downloads. Open Suna to restart.")
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        worker = scope.launch {
            val messages = launch {
                queue.entries.collect { entries ->
                    if (Build.VERSION.SDK_INT < 33 ||
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                        notifications.notify(ID, notification(entries))
                    }
                    delay(1000)
                }
            }
            try {
                queue.drain()
            } finally {
                messages.cancel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelfResult(lastStart)
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(entries: List<Transfer>): Notification {
        val remaining = entries.filter { it.active || it.state == TransferState.Queued }
        val entry = remaining.firstOrNull { it.active } ?: remaining.firstOrNull()
        val open = Intent(this, MainActivity::class.java).setAction("$packageName.DOWNLOADS")
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val total = entry?.original?.bytes ?: -1
        val bytes = entry?.reading?.bytes ?: 0
        val percent = if (total <= 0L) 0 else (bytes * 100 / total).coerceIn(0, 100).toInt()
        val details = listOfNotNull(
            if (total > 0) "$percent%" else "Saving audio",
            entry?.reading?.takeIf { it.bytesPerSecond > 0 }?.rateLabel,
            entry?.reading?.timeLabel,
            if (remaining.size > 1) "${remaining.size - 1} queued" else null,
        ).joinToString(" · ")
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_download).setOngoing(true).setOnlyAlertOnce(true)
            .setContentTitle(entry?.song?.item?.title ?: "Downloads")
            .setContentText(details).setProgress(100, percent, total <= 0)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_PROGRESS)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
            .apply {
                if (entry != null) {
                    val cancel = Intent(this@DownloadService, DownloadService::class.java)
                        .setAction(CANCEL).putExtra("id", entry.id)
                    val action = PendingIntent.getService(this@DownloadService, entry.id.toInt(), cancel, flags)
                    addAction(Notification.Action.Builder(Icon.createWithResource(this@DownloadService,
                        R.drawable.ic_close), "Cancel song", action).build())
                }
                if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }.build()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        queue.stop("Android’s background time limit was reached. Open Suna to restart.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (worker?.isActive == true) queue.stop("Interrupted · restart to save")
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "downloads"
        const val ID = 4082
        const val CANCEL = "com.suna.player.CANCEL_DOWNLOAD"
    }
}
