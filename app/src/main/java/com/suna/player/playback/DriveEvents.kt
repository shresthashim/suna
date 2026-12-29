package com.suna.player.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import java.io.Closeable

/** Playback can keep a descriptor open after the activity stops observing the library. */
internal fun Context.observeDrives(eject: (String) -> Unit, refresh: () -> Unit): Closeable {
    if (Build.VERSION.SDK_INT >= 30) return observeVolumes(eject, refresh)
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val volume = IntentCompat.getParcelableExtra(intent, StorageVolume.EXTRA_STORAGE_VOLUME,
                StorageVolume::class.java)
            if (volume?.isPrimary == true) return
            val id = volume?.uuid ?: intent.data?.lastPathSegment ?: return
            when (intent.action) {
                Intent.ACTION_MEDIA_EJECT -> eject(id.lowercase())
                Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED -> refresh()
            }
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_MEDIA_EJECT)
        addAction(Intent.ACTION_MEDIA_MOUNTED)
        addAction(Intent.ACTION_MEDIA_UNMOUNTED)
        addDataScheme("file")
    }
    ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    return Closeable { unregisterReceiver(receiver) }
}

@RequiresApi(30)
private fun Context.observeVolumes(eject: (String) -> Unit, refresh: () -> Unit): Closeable {
    val manager = getSystemService(StorageManager::class.java)
    val callback = object : StorageManager.StorageVolumeCallback() {
        override fun onStateChanged(volume: StorageVolume) {
            if (volume.isPrimary) return
            val id = volume.mediaStoreVolumeName ?: volume.uuid ?: return
            when (volume.state) {
                Environment.MEDIA_EJECTING -> eject(id.lowercase())
                Environment.MEDIA_MOUNTED, Environment.MEDIA_MOUNTED_READ_ONLY,
                Environment.MEDIA_UNMOUNTED, Environment.MEDIA_BAD_REMOVAL -> refresh()
            }
        }
    }
    manager.registerStorageVolumeCallback(mainExecutor, callback)
    return Closeable { manager.unregisterStorageVolumeCallback(callback) }
}
