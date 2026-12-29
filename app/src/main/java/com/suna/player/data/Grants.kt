package com.suna.player.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** This snapshot is in memory only. A cached database row is never a permission grant. */
internal data class Grants(
    val sources: Set<String>,
    val selectedVideos: Set<String>? = null,
    val offlineTrees: Set<String> = emptySet(),
) {
    fun allows(file: Media): Boolean = file.source in sources &&
        (!file.video || !file.source.startsWith("store:") || selectedVideos == null || file.uri in selectedVideos)

    fun without(source: String) = copy(sources = sources - source)
}

// Before API 29 the removable drive's UUID is part of DATA. Later MediaStore
// versions give it a separate collection and expose only the relative folder.
internal fun Media.legacyDrive(): String? {
    if (!source.startsWith("store:external:") || !folder.startsWith("/storage/")) return null
    return folder.removePrefix("/storage/").substringBefore('/').lowercase()
}

internal fun Media.onDrive(id: String): Boolean =
    if (source.startsWith("store:external:")) legacyDrive() == id.lowercase() else volume(source) == id

internal fun Media.onCard(): Boolean = when {
    source.startsWith("store:external:") -> legacyDrive()?.matches(driveId) == true
    !source.startsWith("store:") || source.startsWith("store:external_primary:") -> false
    else -> volume(source)?.matches(driveId) == true
}

// ExternalStorageProvider uses the filesystem UUID for portable drives. Other providers
// and logical roots such as primary and home have independent document identities.
private val driveId = Regex("[a-f0-9]{4}-[a-f0-9]{4}|[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}")

internal fun disconnectedTrees(trees: Set<String>, mounted: Set<String>): Set<String> =
    trees.filterTo(mutableSetOf()) { tree ->
        val id = volume(tree)
        id != null && driveId.matches(id) && id !in mounted
    }

private fun Context.mountedDrives() = getSystemService(StorageManager::class.java).storageVolumes
    .filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
    .mapNotNullTo(mutableSetOf()) { it.uuid?.lowercase() }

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
    if (trees.isEmpty()) return Grants(sources, selected)
    val readable = contentResolver.persistedUriPermissions.mapNotNullTo(mutableSetOf()) {
        it.uri.toString().takeIf { key -> it.isReadPermission && key in trees }
    }
    val offline = disconnectedTrees(readable, mountedDrives())
    sources += readable - offline
    return Grants(sources, selected, offline)
}

internal suspend fun Catalog.currentGrants(options: Options? = null): Grants =
    withContext(Dispatchers.IO) { context.grants(options ?: settings.read()) }
