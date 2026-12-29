package com.suna.player.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** This snapshot is in memory only. A cached database row is never a permission grant. */
internal data class Grants(val sources: Set<String>, val selectedVideos: Set<String>? = null) {
    fun allows(file: Media): Boolean = file.source in sources &&
        (!file.video || !file.source.startsWith("store:") || selectedVideos == null || file.uri in selectedVideos)

    fun without(source: String) = copy(sources = sources - source)
}

internal fun Media.onDrive(id: String): Boolean {
    // Android 8 and 9 combine all MediaStore drives into a single external collection.
    if (source.startsWith("store:external:")) {
        return folder.startsWith("/storage/") &&
            folder.removePrefix("/storage/").substringBefore('/').equals(id, ignoreCase = true)
    }
    return volume(source) == id
}

internal fun Context.volumes(): Set<String> = if (Build.VERSION.SDK_INT >= 29)
    MediaStore.getExternalVolumeNames(this) else setOf("external")

internal suspend fun Context.grants(options: Options, volumes: Set<String> = volumes()): Grants {
    val access = access()
    val sources = mutableSetOf<String>()
    val selected = if (access.partial) hashSetOf<String>() else null
    for (volume in volumes) {
        if (access.audio) sources += "store:$volume:false"
        if (access.video || access.partial) sources += "store:$volume:true"
        if (selected != null) {
            // Android 14+ can change this selection without changing MediaStore generation.
            val base = MediaStore.Video.Media.getContentUri(volume)
            contentResolver.query(base, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use {
                while (it.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    selected += ContentUris.withAppendedId(base, it.getLong(0)).toString()
                }
            }
        }
    }
    val trees = options[Pref.folders]
    if (trees.isNotEmpty()) contentResolver.persistedUriPermissions.forEach {
        if (it.isReadPermission && it.uri.toString() in trees) sources += it.uri.toString()
    }
    return Grants(sources, selected)
}

internal suspend fun Catalog.currentGrants(options: Options? = null): Grants =
    withContext(Dispatchers.IO) { context.grants(options ?: settings.read()) }
