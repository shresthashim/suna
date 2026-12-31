package com.suna.player

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.Closeable
import java.io.File
import java.io.OutputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

private fun shell(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
        .bufferedReader().use { it.readText() }

internal fun grantMediaAccess(video: Boolean = false) {
    val context = instrumentation.targetContext
    val permission = when {
        Build.VERSION.SDK_INT < 33 -> Manifest.permission.READ_EXTERNAL_STORAGE
        video -> Manifest.permission.READ_MEDIA_VIDEO
        else -> Manifest.permission.READ_MEDIA_AUDIO
    }
    if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return
    if (Build.VERSION.SDK_INT >= 28) instrumentation.uiAutomation.grantRuntimePermission(context.packageName, permission)
    else shell("pm grant " + context.packageName + " " + permission)
    check(context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
}

/** Publish unique fixture files through the device's media provider. No app write permission. */
internal class TestMedia : Closeable {
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val owned = mutableMapOf<Uri, File?>()

    fun asset(name: String, mime: String, asset: String, damaged: Boolean = false): Uri =
        create(name, mime, damaged) { out -> instrumentation.context.assets.open(asset).use { it.copyTo(out) } }

    fun create(name: String, mime: String, damaged: Boolean = false, write: (OutputStream) -> Unit): Uri {
        val video = mime.startsWith("video/")
        require(File(name).name == name)
        if (Build.VERSION.SDK_INT < 29) {
            grantMediaAccess(video)
            // The legacy scanner needs a shared, app-owned directory before scoped storage.
            @Suppress("DEPRECATION")
            val folder = checkNotNull(context.externalMediaDirs.firstOrNull())
            val file = File(folder, name)
            check(file.createNewFile())
            try {
                file.outputStream().use(write)
                val result = CompletableFuture<Uri?>()
                MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf(mime)) { _, uri ->
                    result.complete(uri)
                }
                val uri = checkNotNull(result.get(10, TimeUnit.SECONDS)) { "Scanner did not return " + name }
                owned[uri] = file
                // The old scanner needs valid bytes to identify the container before the damage test.
                if (damaged) file.writeBytes(ByteArray(8192) { 42 })
                return uri
            } catch (failure: Throwable) {
                file.delete()
                throw failure
            }
        }
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val uri = checkNotNull(resolver.insert(collection, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        owned[uri] = null
        checkNotNull(resolver.openOutputStream(uri)).use { out ->
            if (damaged) out.write(ByteArray(8192) { 42 }) else write(out)
        }
        check(resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1)
        return uri
    }

    fun remove(uri: Uri) {
        check(owned.containsKey(uri))
        val file = owned.getValue(uri)
        if (file == null) {
            check(resolver.delete(uri, null, null) == 1)
        } else {
            // Before scoped storage the test process cannot delete provider rows. Limit
            // the shell operation to the exact scanner result for this newly created file.
            // Some containers (including Opus on API 26) get a generic file URI.
            check(Regex("content://media/external/(audio/media|video/media|file)/[0-9]+").matches(uri.toString()))
            resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)!!.use { cursor ->
                check(cursor.moveToFirst() && File(cursor.getString(0)).canonicalFile == file.canonicalFile)
            }
            val reply = shell("content delete --uri " + uri)
            check(!file.exists() || file.delete()) { reply }
            resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)!!.use {
                check(!it.moveToFirst()) { reply }
            }
        }
        owned.remove(uri)
    }

    override fun close() {
        owned.keys.toList().forEach(::remove)
    }
}
