package com.suna.player

import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suna.player.data.*
import com.suna.player.design.SunaTheme
import com.suna.player.online.*
import com.suna.player.playback.SessionLink
import com.suna.player.ui.*
import com.suna.player.downloads.*
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DownloadTest {
    @get:Rule val screen = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<Suna>()

    // The default suite uses four seconds of silence and never fetches a recording.
    private val wave by lazy {
        ByteBuffer.allocate(44 + 4 * 48_000 * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(capacity() - 8).put("WAVEfmt ".toByteArray()).putInt(16)
            putShort(1).putShort(2).putInt(48_000).putInt(192_000).putShort(4).putShort(16)
            put("data".toByteArray()).putInt(capacity() - 44)
        }.array()
    }
    private val song = streamResult("sunafile", "Amber light", "Mira", "", 4, null)!!.copy(downloadable = true)
    private val original by lazy { Original(song, OriginalType.Wave, wave.size.toLong()) }
    private val transfer by lazy { transferOf(wave) }

    private fun transferOf(data: ByteArray): OriginalTransfer = { file, destination, progress ->
        val input = data.inputStream().buffered()
        input.checkContainer(file.type)
        destination { out -> copyOriginal(input, out, file.bytes, { true }, progress) }
    }

    private fun newDocument(suffix: String = ".wav"): Pair<File, Uri> {
        val root = File(app.cacheDir, "download-checks").also { it.mkdirs() }
        val file = File.createTempFile("Suna", suffix, root)
        return file to FileProvider.getUriForFile(app, app.packageName + ".testdocuments", file)
    }

    private fun online(value: Boolean) = runBlocking {
        app.settings.set(Pref.online, value)
        withTimeout(8_000) { app.settings.values.first { it?.get(Pref.online) == value } }
        Unit
    }

    @Test fun savingInTheBackgroundOutlivesTheDialogAndNeverReusesAPickerGrant() {
        val app = app
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val (file, uri) = newDocument()
        val release = CompletableDeferred<Unit>()
        val scope = screen.activity.lifecycleScope
        val dialog = OnlineDownload(model, scope, { original }) { song, destination, progress ->
            progress(1024)
            release.await()
            transfer(song, destination, progress)
        }
        try {
            online(true)
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            Box(Modifier.systemBarsPadding()) { TransferScreen() }
                            DownloadProgress(dialog)
                        }
                    }
                }
            }
            screen.runOnIdle { dialog.inspect(song.item) }
            screen.waitUntil(8_000) { dialog.offer != null }
            screen.onNodeWithText("Choose location").performClick()
            screen.runOnIdle {
                model.picker.started(checkNotNull(model.picker.pending))
                dialog.save(checkNotNull(model.picker.finish()).id, uri)
            }
            screen.waitUntil(12_000) { dialog.progress.value.bytes == 1024L }
            screen.onNodeWithText("Run in background").performClick()
            screen.onNode(isDialog()).assertDoesNotExist()
            screen.runOnIdle {
                assertNull(dialog.saving)
                assertNull(app.downloads.enqueue(original, uri, { original }, transfer))
            }
            screen.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            release.complete(Unit)
            val done = runBlocking {
                withTimeout(15_000) { app.downloads.entries.first { rows -> rows.any { it.saved?.file?.uri == uri.toString() } } }
            }.single { it.saved?.file?.uri == uri.toString() }
            assertArrayEquals(wave, file.readBytes())
            screen.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            screen.onNodeWithContentDescription("File details for Amber light").assertIsDisplayed()
            screen.runOnIdle {
                app.downloads.restart(done.id)
                assertEquals(done, app.downloads.entries.value.single { it.id == done.id })
                app.downloads.clearFinished()
            }
            assertArrayEquals(wave, file.readBytes())
        } finally {
            release.complete(Unit)
            screen.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            screen.runOnUiThread { dialog.cancel() }
            online(initial[Pref.online])
            file.delete()
        }
    }

    @Test fun queueAdvancesAfterPauseAndFailureAndOptOutCancelsActiveWork() {
        if (Build.VERSION.SDK_INT < 29) return
        val app = app
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val queue = screen.runOnUiThread { app.downloads }
        val next = original.copy(track = streamResult("second", "Light rain", "Mira", "", 4, null)!!
            .copy(downloadable = true))
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val blocked: OriginalTransfer = { _, _, progress ->
            progress(wave.size / 2L)
            started.complete(Unit)
            try { awaitCancellation() } finally { cancelled.complete(Unit) }
        }
        val failed: OriginalTransfer = { _, _, _ -> throw IOException("Simulated interruption") }
        try {
            online(true)
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) { Box(Modifier.systemBarsPadding()) { TransferScreen() } }
                    }
                }
            }
            screen.runOnIdle {
                queue.clearFinished()
                assertNotNull(queue.enqueue(original, null, { original }, blocked))
                assertNotNull(queue.enqueue(next, null, { next }, failed))
                assertNull(queue.enqueue(original, null, { original }, blocked))
            }
            screen.waitUntil(10_000) { started.isCompleted && queue.entries.value.first().reading.bytes > 0 }
            screen.onNodeWithText("Queued").assertIsDisplayed()
            screen.onRoot().captureFixture("downloads")
            screen.onNodeWithContentDescription("Pause Amber light").performClick()
            screen.waitUntil(8_000) { cancelled.isCompleted && queue.entries.value.any { it.state == TransferState.Failed } }
            screen.onNodeWithContentDescription("Restart Light rain").assertIsDisplayed()
            screen.onNodeWithContentDescription("Restart Amber light").performClick()
            screen.waitUntil(8_000) { queue.entries.value.any { it.active } }
            screen.onNodeWithContentDescription("Cancel Amber light").performClick()
            screen.waitUntil(5_000) { queue.entries.value.size == 1 }
            screen.onNodeWithText("Clear history").performClick()
            screen.runOnIdle {
                assertTrue(queue.entries.value.isEmpty())
                assertNotNull(queue.enqueue(original, null, { original }, blocked))
            }
            screen.waitUntil(8_000) { queue.entries.value.any { it.active } }
            online(false)
            screen.waitUntil(5_000) { queue.entries.value.isEmpty() }
            screen.runOnIdle { assertNull(queue.enqueue(original, null, { original }, blocked)) }
        } finally {
            screen.runOnUiThread { queue.entries.value.forEach { queue.cancel(it.id) } }
            online(initial[Pref.online])
        }
    }


    @Test fun interruptedMusicSaveRestoresPausedWithoutReusingTheDocumentGrant() {
        if (Build.VERSION.SDK_INT < 29) return
        val phase = InstrumentationRegistry.getArguments().getString("sunaRestart")
        val initial = runBlocking { app.settings.read() }
        val queue = screen.runOnUiThread { app.downloads }
        val pending = File(app.noBackupFilesDir, "pending-downloads")
        val recording = youtubeResult("restartSong", "Morning", "Mira", "", 4, null)!!.copy(downloadable = true)
        val file = Original(recording, OriginalType.M4a, 512_000, parallel = true)
        val blocked: OriginalTransfer = { _, _, _ -> awaitCancellation() }
        if (phase == "restore") {
            assertTrue(initial[Pref.online])
            screen.waitUntil(8_000) { queue.entries.value.isNotEmpty() }
            val item = queue.entries.value.single()
            assertEquals(TransferState.Paused, item.state)
            assertTrue(item.inMusic)
            assertEquals(recording.item.uri, item.song.item.uri)
            assertEquals(recording.item.title, item.song.item.title)
            assertEquals(OriginalType.M4a, item.song.format)
            assertTrue(item.song.fast)
            assertNull(item.original)
            online(false)
            screen.waitUntil(5_000) { queue.entries.value.isEmpty() && !pending.exists() }
            return
        }
        val (document, uri) = newDocument()
        try {
            online(true)
            if (phase == "prepare" && Build.VERSION.SDK_INT >= 33) {
                // The general test ran with notifications denied. Exercise the allowed path
                // on a freshly cleared emulator before preparing the interrupted transaction.
                InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                    app.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
                val manager = checkNotNull(app.getSystemService(android.app.NotificationManager::class.java))
                fun progress() = manager.activeNotifications.firstOrNull {
                    it.notification.channelId == "downloads"
                }?.notification
                screen.runOnIdle { assertNotNull(queue.enqueue(file, null, { file }, blocked)) }
                screen.waitUntil(8_000) {
                    queue.entries.value.singleOrNull()?.active == true &&
                        progress()?.actions?.any { it.title == "Cancel song" } == true
                }
                val notice = checkNotNull(progress())
                assertNotNull(notice.contentIntent)
                assertEquals(android.app.Notification.VISIBILITY_PRIVATE, notice.visibility)
                assertEquals(recording.item.title, notice.extras.getString(android.app.Notification.EXTRA_TITLE))
                notice.actions.single { it.title == "Cancel song" }.actionIntent.send()
                screen.waitUntil(8_000) { queue.entries.value.isEmpty() && progress() == null }
                android.util.Log.i("SunaDownload", "Verified notification and cancellation")
            }
            screen.runOnIdle {
                queue.clearFinished()
                assertNotNull(queue.enqueue(file, null, { file }, blocked))
                assertNotNull(queue.enqueue(original, uri, { original }, blocked))
            }
            screen.waitUntil(10_000) {
                queue.entries.value.firstOrNull()?.active == true &&
                    runCatching { decodePending(pending.readBytes()).single().item.uri == recording.item.uri }
                        .getOrDefault(false)
            }
            assertEquals(0L, document.length())
            if (phase == "prepare") return
            online(false)
            screen.waitUntil(5_000) { queue.entries.value.isEmpty() && !pending.exists() }
        } finally {
            if (phase != "prepare") {
                screen.runOnUiThread { queue.clear() }
                document.delete()
                online(initial[Pref.online])
            }
        }
    }

    @Test fun retryingAFailureCannotOverflowThePendingJournal() {
        if (Build.VERSION.SDK_INT < 29) return
        val initial = runBlocking { app.settings.read() }
        val queue = screen.runOnUiThread { app.downloads }
        val songs = List(QUEUE_LIMIT) { n ->
            streamResult("full$n", "Rain $n", "Mira", "", 4, null)!!.copy(downloadable = true)
        }
        try {
            online(true)
            val failed = screen.runOnIdle {
                queue.clearFinished()
                checkNotNull(queue.enqueue(original, null, { original }) { _, _, _ -> throw IOException() })
            }
            screen.waitUntil(8_000) { queue.entries.value.singleOrNull()?.state == TransferState.Failed }
            screen.runOnIdle {
                assertEquals(QUEUE_LIMIT, queue.enqueueBatch(songs, Provider.Audius, { awaitCancellation() }, transfer))
                queue.restart(failed)
                val entries = queue.entries.value
                assertEquals(TransferState.Failed, entries.single { it.id == failed }.state)
                assertEquals(QUEUE_LIMIT, entries.count { !it.finished })
                queue.cancel(entries.last().id)
                queue.restart(failed)
                assertEquals(QUEUE_LIMIT, queue.entries.value.count { !it.finished })
                assertEquals(TransferState.Queued, queue.entries.value.single { it.id == failed }.state)
                queue.clear()
            }
        } finally {
            screen.runOnUiThread { queue.clear() }
            online(initial[Pref.online])
        }
    }

    @Test fun wifiOnlyKeepsMusicQueuedUntilTheListenerAllowsMobileData() {
        // Only the disposable CI emulator can request a radio change.
        if (InstrumentationRegistry.getArguments().getString("sunaNetworkFixture") != "true") return
        val emulator = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun shell(command: String) = android.os.ParcelFileDescriptor
            .AutoCloseInputStream(emulator.executeShellCommand(command)).bufferedReader().use { it.readText().trim() }
        check(shell("getprop ro.kernel.qemu") == "1" || shell("getprop ro.boot.qemu") == "1")
        val wifi = shell("settings get global wifi_on") == "1"
        val connectivity = checkNotNull(app.getSystemService(android.net.ConnectivityManager::class.java))
        val initial = runBlocking { app.settings.read() }
        val queue = screen.runOnUiThread { app.downloads }
        val started = CompletableDeferred<Unit>()
        val blocked: OriginalTransfer = { _, _, _ -> started.complete(Unit); awaitCancellation() }
        try {
            online(true)
            shell("svc wifi disable")
            screen.waitUntil(12_000) {
                connectivity.getNetworkCapabilities(connectivity.activeNetwork)
                    ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) != true
            }
            runBlocking { app.settings.set(Pref.wifiDownloads, true) }
            screen.waitUntil(5_000) { app.settings.values.value?.get(Pref.wifiDownloads) == true }
            screen.runOnIdle {
                queue.clearFinished()
                queue.visible(true)
                assertNotNull(queue.enqueue(original, null, { original }, blocked))
                assertEquals(TransferState.Waiting, queue.entries.value.single().state)
                assertFalse(started.isCompleted)
            }
            runBlocking { app.settings.set(Pref.wifiDownloads, false) }
            screen.waitUntil(8_000) { started.isCompleted && queue.entries.value.singleOrNull()?.active == true }
            runBlocking { app.settings.set(Pref.wifiDownloads, true) }
            screen.waitUntil(5_000) { queue.entries.value.singleOrNull()?.state == TransferState.Waiting }
        } finally {
            screen.runOnUiThread { queue.clear(); queue.visible(false) }
            if (wifi) shell("svc wifi enable")
            runBlocking { app.settings.set(Pref.wifiDownloads, initial[Pref.wifiDownloads]) }
            online(initial[Pref.online])
        }
    }

    @Test fun batchesRejectWrongProvidersAndDuplicatesAndContinueAfterAFileFails() {
        if (Build.VERSION.SDK_INT < 29) return
        val app = app
        val initial = runBlocking { app.settings.read() }
        val queue = screen.runOnUiThread { app.downloads }
        val unique = "test" + System.nanoTime()
        val songs = (0..3).map { n ->
            streamResult("batch$n", "Rain $unique $n", "Mira", "", 4, null)!!.copy(downloadable = n != 0)
        }
        val wrong = youtubeResult("anotherSong", "Sun", "Mira", "", 4, null)!!
        val calls = mutableListOf<String>()
        try {
            online(true)
            screen.runOnIdle {
                queue.clearFinished()
                val count = queue.enqueueBatch(songs + songs + wrong, Provider.Audius, { uri ->
                    calls.add(uri)
                    if (uri == songs[2].item.uri) throw CatalogError(404)
                    original.copy(track = songs.single { it.item.uri == uri })
                }, transfer)
                assertEquals(3, count)
            }
            screen.waitUntil(20_000) {
                queue.entries.value.size == 3 && queue.entries.value.all { it.finished }
            }
            screen.runOnIdle { assertEquals(songs.drop(1).map { it.item.uri }, calls) }
            val done = queue.entries.value
            assertEquals(listOf(TransferState.Complete, TransferState.Failed, TransferState.Complete),
                done.map { it.state })
            for (receipt in done.mapNotNull { it.saved }) {
                assertTrue(receipt.inMusic)
                assertTrue(receipt.file.file.contains(unique))
                assertArrayEquals(wave, app.contentResolver.openInputStream(receipt.file.uri.toUri())!!.use { it.readBytes() })
            }
        } finally {
            val owned = queue.entries.value.filter { it.song.item.title.contains(unique) }
            screen.runOnUiThread { owned.forEach { queue.cancel(it.id) } }
            owned.mapNotNull { it.saved }.forEach {
                if (it.file.file.contains(unique)) app.contentResolver.delete(it.file.uri.toUri(), null, null)
            }
            online(initial[Pref.online])
        }
    }

    @Test fun aPausedFinalWriteLeavesThePickerFileEmptyAndNoReceipt() {
        val (file, uri) = newDocument()
        try {
            assertThrows(IOException::class.java) {
                runBlocking {
                    app.saveToDevice(original, uri, { true }, transfer, claimCommit = { false }) {}
                }
            }
            assertEquals(0, file.length())
        } finally {
            file.delete()
        }
    }

    @Test fun pickerPreservesTheOriginalAndRejectsEveryNonemptyDestination() {
        val (file, uri) = newDocument()
        try {
            val result = runBlocking { app.saveToDevice(original.copy(bytes = -1), uri, { true }, transfer) {} }
            assertFalse(result.inMusic)
            assertEquals(file.name, result.file.file)
            assertEquals(wave.size.toLong(), result.file.size)
            assertEquals(16, result.audio?.bitDepth)
            assertEquals(48_000, result.audio?.rate)
            assertArrayEquals(wave, file.readBytes())
            assertThrows(IOException::class.java) {
                runBlocking { app.saveToDevice(original, uri, { true }, transfer) {} }
            }
            assertArrayEquals(wave, file.readBytes())
        } finally {
            file.delete()
        }
    }

    @Test fun savedFlacRetainsTheOriginalSamplesAndReportsSourcePrecision() {
        val bytes = InstrumentationRegistry.getInstrumentation().context.assets
            .open("codecs/high-resolution.flac").use { it.readBytes() }
        val source = Original(song, OriginalType.Flac, bytes.size.toLong())
        val (file, uri) = newDocument(".flac")
        try {
            val result = runBlocking { app.saveToDevice(source, uri, { true }, transferOf(bytes)) {} }
            assertArrayEquals(bytes, file.readBytes())
            // Android 8.0 images without a FLAC extractor can still save the original.
            if (Build.VERSION.SDK_INT == 26 && result.audio == null) return
            val info = checkNotNull(result.audio)
            assertEquals("audio/flac", info.mime)
            assertEquals(listOf("24-bit", "96 kHz", "Mono"), info.audioDetails())
        } finally {
            file.delete()
        }
    }

    @Test fun pickerRollsBackInterruptedTransfersAndOptOutPreventsTheWrite() {
        val (file, uri) = newDocument()
        try {
            val partial: OriginalTransfer = { _, destination, _ ->
                destination { out -> out.write(wave, 0, 128); throw IOException("Interrupted") }
            }
            assertThrows(IOException::class.java) {
                runBlocking { app.saveToDevice(original, uri, { true }, partial) {} }
            }
            assertEquals(0L, file.length())
            var called = false
            val forbidden: OriginalTransfer = { _, _, _ -> called = true }
            assertThrows(IOException::class.java) {
                runBlocking { app.saveToDevice(original, uri, { false }, forbidden) {} }
            }
            assertThrows(IOException::class.java) {
                runBlocking {
                    app.saveToDevice(original.copy(track = song.copy(downloadable = false)), uri, { true }, forbidden) {}
                }
            }
            assertFalse(called)
            assertEquals(0L, file.length())
        } finally {
            file.delete()
        }
    }

    @Test fun deniedTruncatedOrCancelledAacCannotLeaveAPartialSong() = runBlocking {
        val source = AudioFixture(withPlaylist = true)
        val file = source.client.inspect(source.uri).let { it.choose(it.choices.single { f -> f.type == OriginalType.Aac }) }
        val (target, uri) = newDocument(".aac")
        try {
            suspend fun save(progress: (Long) -> Unit = {}) =
                app.saveToDevice(file, uri, { source.enabled }, source.client::save, progress = progress)

            source.segmentStatus = 403
            val error = runCatching { save() }.exceptionOrNull()
            assertEquals(403, (error as? CatalogError)?.status)
            assertEquals(0L, target.length())
            assertEquals(1, source.segments.get())

            source.segmentStatus = 200
            source.segmentData = source.adts.copyOf(source.adts.size - 1)
            assertTrue(runCatching { save() }.exceptionOrNull() is DownloadUnavailable)
            assertEquals(0L, target.length())

            source.segmentData = null
            source.mediaList = source.mediaList.replace("#EXTINF:2.438,", "#EXTINF:1.0,")
            assertTrue(runCatching { save() }.exceptionOrNull() is DownloadUnavailable)
            assertEquals(0L, target.length())

            source.mediaList = source.mediaList.replace("#EXTINF:1.0,", "#EXTINF:2.438,")
            val pending = async { save { cancel() } }
            assertTrue(runCatching { pending.await() }.exceptionOrNull() is CancellationException)
            assertEquals(0L, target.length())
            assertEquals(0, source.opens)
        } finally {
            target.delete()
        }
        Unit
    }

    @Test fun interruptedMusicSaveIsRemovedAndRepeatedSavesUseDifferentFiles() {
        if (Build.VERSION.SDK_INT < 29) {
            assertThrows(IOException::class.java) {
                runBlocking { app.saveToDevice(original, null, { true }, transfer) {} }
            }
            return
        }
        val resolver = app.contentResolver
        val name = "Suna" + System.nanoTime()
        val unique = original.copy(track = song.copy(item = Item(song.item.media.copy(title = name))))
        val target = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        fun matchingRows(): Int {
            @Suppress("DEPRECATION")
            val selection = MediaStore.setIncludePending(target)
            return resolver.query(selection, arrayOf("_id"), "_display_name LIKE ?",
                arrayOf("%$name%"), null)!!.use { it.count }
        }
        assertEquals(0, matchingRows())
        val partial: OriginalTransfer = { _, destination, _ ->
            destination { out ->
                out.write(wave, 0, 1024)
                assertEquals(1, matchingRows())
                throw IOException("Connection lost")
            }
        }
        assertThrows(IOException::class.java) {
            runBlocking { app.saveToDevice(unique, null, { true }, partial) {} }
        }
        assertEquals(0, matchingRows())
        val owned = mutableListOf<Uri>()
        try {
            repeat(2) {
                val result = runBlocking { app.saveToDevice(unique, null, { true }, transfer) {} }
                owned += result.file.uri.toUri()
                assertTrue(result.inMusic)
                assertTrue(result.file.file.contains(name))
            }
            assertNotEquals(owned[0], owned[1])
            assertEquals(2, matchingRows())
            for (uri in owned) assertArrayEquals(wave, resolver.openInputStream(uri)!!.use { it.readBytes() })
        } finally {
            owned.forEach { resolver.delete(it, null, null) }
        }
    }

    @Test fun saveFromOnlineResultsThenPlayTheLocalFileWithOnlineMusicOff() {
        exerciseSave(OriginalType.Wave)
    }

    @Test fun saveSelectedYouTubeRecordingFromTheMenuAndPlayItOffline() {
        exerciseSave(OriginalType.M4a)
    }

    @Test fun saveOpusFromTheFormatPickerAndPlayItOffline() {
        exerciseSave(OriginalType.Opus)
    }

    @Test fun optIntoFastDownloadAndPlayTheCombinedFileOffline() {
        exerciseSave(OriginalType.M4a, parallel = true)
    }

    @Test fun fastDownloadRetriesOneCompleteM4aWithoutForgettingThePreference() {
        exerciseSave(OriginalType.M4a, parallel = true, rejectParts = true)
    }

    @Test fun fastDownloadSurvivesNewDialogsAndTheTransferShowsRateAndTime() {
        val initial = runBlocking { app.settings.read() }
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val scope = screen.activity.lifecycleScope
        val source = AudioFixture(parallel = true, withPlaylist = true, largeM4a = true)
        val track = youtubeResult(source.id, "Amber light", "Mira", "", 90, null)!!.item
        val (file, uri) = newDocument(".m4a")
        fun fresh() = OnlineDownload(model, scope, source.client::inspect) { original, _, progress ->
            progress(original.bytes / 10)
            delay(700)
            progress(original.bytes / 3)
            awaitCancellation()
        }
        val active = androidx.compose.runtime.mutableStateOf(fresh())
        fun reopen() {
            screen.runOnIdle {
                active.value.cancel()
                active.value = fresh()
                active.value.inspect(track)
            }
            screen.waitUntil(8_000) { active.value.offer != null }
            screen.onNodeWithText("M4A").performClick()
        }
        try {
            online(true)
            rememberFast(false)
            screen.setContent { SunaTheme(model.options) { DownloadProgress(active.value) } }
            reopen()
            screen.onNodeWithText("Fast Download").assertIsOff().performClick().assertIsOn()
            screen.waitUntil(8_000) { app.settings.values.value?.get(Pref.fastDownload) == true }
            screen.onNodeWithText("AAC").performClick()
            screen.onNodeWithText("Fast Download").assertDoesNotExist()
            screen.onNodeWithText("M4A").performClick()
            screen.onNodeWithText("Fast Download").assertIsOn()
            reopen()
            screen.onNodeWithText("Fast Download").assertIsOn().performClick()
            screen.waitUntil(8_000) { app.settings.values.value?.get(Pref.fastDownload) == false }
            reopen()
            screen.onNodeWithText("Fast Download").assertIsOff()
            screen.onNodeWithText("Choose location").performClick()
            screen.runOnIdle {
                model.picker.started(checkNotNull(model.picker.pending))
                active.value.save(checkNotNull(model.picker.finish()).id, uri)
            }
            screen.waitUntil(8_000) { active.value.progress.value.secondsLeft != null }
            screen.onNode(hasText("/s", substring = true) and hasText("left", substring = true)).assertIsDisplayed()
            screen.onNode(isDialog()).captureFixture("download-progress")
            screen.onNodeWithText("Cancel").performClick()
            screen.runOnIdle { assertNull(active.value.saving) }
        } finally {
            screen.runOnUiThread { active.value.cancel() }
            file.delete()
            rememberFast(initial[Pref.fastDownload])
            online(initial[Pref.online])
        }
    }

    private fun rememberFast(value: Boolean) = runBlocking {
        app.settings.set(Pref.fastDownload, value)
        withTimeout(8_000) { app.settings.values.first { it?.get(Pref.fastDownload) == value } }
        Unit
    }

    @Test fun confirmAacAfterDeniedOpusAndPlayItOffline() {
        exerciseSave(OriginalType.Aac, declined = OriginalType.Opus)
    }

    @Test fun confirmAacAfterDeniedM4aAndPlayItOffline() {
        exerciseSave(OriginalType.Aac, declined = OriginalType.M4a)
    }

    private fun exerciseSave(
        type: OriginalType, declined: OriginalType? = null, parallel: Boolean = false, rejectParts: Boolean = false,
    ) {
        val youtube = type != OriginalType.Wave
        val first = declined ?: type
        val initial = runBlocking { app.settings.read() }
        val fresh = InstrumentationRegistry.getArguments().getString("sunaFreshInstall") == "true"
        if (fresh) assertFalse(app.access().audio)
        val model = screen.runOnUiThread { ViewModelProvider(screen.activity)[Model::class.java] }
        val activity = screen.activity
        val source = AudioFixture(parallel = true, withPlaylist = youtube, largeM4a = true)
        if (rejectParts) source.rangeStatus = 416
        if (declined != null) source.status = 403
        // Simulate a stale result duration. The player returns the actual two-second clip.
        val result = if (youtube) youtubeResult(source.id, "Amber light", "Mira", "", 90, null)!!
            .copy(cover = null) else song
        val capture = when {
            declined != null -> "recover-" + declined.extension
            rejectParts -> "single-retry"
            parallel -> "fast"
            type == OriginalType.Opus -> "youtube"
            youtube -> "m4a"
            else -> "download"
        }
        val calls = mutableListOf<Discovery>()
        val search = OnlineSearch(app.music, app.catalog, activity.lifecycleScope) { target, _, _ ->
            calls += target
            OnlinePage(songs = listOf(result))
        }
        val download = if (youtube) {
            OnlineDownload(model, activity.lifecycleScope, source.client::inspect, source.client::save)
        } else OnlineDownload(model, activity.lifecycleScope, { id ->
            assertEquals(result.item.uri, id)
            original
        }, transfer)
        val documents = mutableListOf<File>()
        fun confirm(file: Original) {
            if (Build.VERSION.SDK_INT >= 29) {
                screen.onNodeWithText("Save to Music").performClick()
                return
            }
            val (target, uri) = newDocument("." + file.type.extension)
            documents += target
            screen.onNodeWithText("Choose location").performClick()
            screen.runOnIdle {
                val request = checkNotNull(model.picker.pending)
                assertEquals(file.filename, request.name)
                model.picker.started(request)
                download.save(checkNotNull(model.picker.finish()).id, uri)
            }
        }
        val link = screen.runOnUiThread { SessionLink(app) }
        var published: Uri? = null
        try {
            rememberFast(false)
            online(true)
            runBlocking { withTimeout(10_000) { app.engine.filterNotNull().first().awaitRestored() } }
            if (fresh && InstrumentationRegistry.getArguments().getString("sunaPublicFixture") == "true") {
                checkPublicDownload(model)
                online(true)
            }
            if (fresh && youtube && InstrumentationRegistry.getArguments().getString("sunaYouTubeFixture") == "true") {
                checkYouTubeDownload(model)
                online(true)
            }
            screen.setContent {
                CompositionLocalProvider(LocalModel provides model) {
                    SunaTheme(model.options) {
                        Surface(Modifier.fillMaxSize()) {
                            Box(Modifier.systemBarsPadding()) {
                                OnlineScreen(search, download)
                                if (model.panel != null) Panels(search, download)
                                DownloadProgress(download)
                            }
                        }
                    }
                }
            }
            screen.waitUntil(8_000) { model.options[Pref.online] }
            if (!youtube) {
                screen.onNodeWithText("Audius").performClick()
                screen.onNodeWithText("Downloads").performScrollTo().performClick()
            }
            screen.runOnIdle { assertTrue(calls.isEmpty()) }
            screen.onNode(hasSetTextAction()).performTextInput("Amber light Mira")
            screen.onNodeWithContentDescription("Search online").performClick()
            // Compose can be idle while the lifecycle-scoped search still has work queued.
            screen.waitUntil(8_000) {
                screen.onAllNodesWithContentDescription("Download Amber light").fetchSemanticsNodes().size == 1
            }
            screen.runOnIdle {
                val target = if (youtube) Discovery.Search("Amber light Mira", Scope.Songs, Provider.YouTube)
                    else Discovery.Search("Amber light Mira", Scope.Downloads)
                assertEquals(listOf(target), calls)
                assertNull(download.offer)
            }
            screen.onNodeWithContentDescription("Download Amber light").assertIsDisplayed().performClick()
            screen.waitUntil(8_000) { download.offer != null }
            if (youtube) {
                screen.onNodeWithText("Download audio").assertIsDisplayed()
                screen.runOnIdle { download.cancel() }
                screen.onNodeWithContentDescription("Options for Amber light").performClick()
                screen.onNodeWithText("Download audio").assertIsDisplayed().performClick()
                screen.waitUntil(8_000) { download.offer != null }
                screen.runOnIdle { assertEquals(1, calls.size) }
                screen.onNodeWithText("128 kbps", substring = true).assertIsDisplayed()
                screen.onNodeWithText("AAC").assertIsDisplayed()
                screen.onNodeWithText("M4A").performClick()
                screen.onNodeWithText("72 kbps", substring = true).assertIsDisplayed()
                screen.onNodeWithText("Fast Download").assertIsOff()
                screen.onNodeWithText("Two requests", substring = true).assertDoesNotExist()
                if (parallel) screen.onNodeWithText("Fast Download").performClick().assertIsOn()
                if (first == OriginalType.Opus) screen.onNodeWithText("Opus").performClick()
            } else screen.onNodeWithText("Download original").assertIsDisplayed()
            val offered = screen.runOnIdle { checkNotNull(download.offer) }
            assertEquals(first, offered.type)
            assertEquals(parallel, offered.parallel)
            if (youtube) assertEquals(2_000L, offered.track.item.duration)
            screen.onNode(isDialog()).captureFixture("$capture-offer")
            confirm(offered)
            if (declined != null) {
                screen.waitUntil(8_000) { download.reason != null && download.offer != null }
                screen.onNodeWithText("Try another format").assertIsDisplayed()
                screen.onNodeWithText("YouTube Music declined the ${declined.label} download (403).").assertIsDisplayed()
                screen.onNodeWithText(declined.label).assertDoesNotExist()
                screen.onNodeWithText("AAC").assertIsSelected()
                screen.onNodeWithText("Fast Download").assertDoesNotExist()
                val alternative = screen.runOnIdle { checkNotNull(download.offer) }
                assertEquals(type, alternative.type)
                assertEquals(offered.track, alternative.track)
                assertNull(download.saved)
                assertEquals(1, source.fullRequests)
                assertEquals(0, source.manifests.get())
                assertEquals(0, source.segments.get())
                assertTrue(documents.all { it.length() == 0L })
                screen.onNode(isDialog()).captureFixture("$capture-retry")
                confirm(alternative)
            }
            screen.waitUntil(12_000) { download.saved != null }
            val receipt = screen.runOnIdle { checkNotNull(download.saved) }
            val uri = receipt.file.uri.toUri()
            if (receipt.inMusic) published = uri
            val bytes = app.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            if (type == OriginalType.Opus) {
                verifyOpus(bytes)
                assertEquals(48_000, receipt.audio?.rate)
                assertEquals("Opus", receipt.audio?.codec)
                screen.onNodeWithText("Opus", substring = true).assertIsDisplayed()
            } else if (type == OriginalType.Aac) {
                assertArrayEquals(source.adts, bytes)
                assertTrue(receipt.file.file.endsWith(".aac"))
                assertEquals(2, source.manifests.get())
                assertEquals(1, source.segments.get())
                if (documents.isNotEmpty()) assertEquals(0L, documents.first().length())
                screen.onNodeWithText("AAC", substring = true).assertIsDisplayed()
            } else if (youtube) {
                assertArrayEquals(source.aac, bytes)
                screen.onNodeWithText("AAC", substring = true).assertIsDisplayed()
            } else {
                assertArrayEquals(wave, bytes)
                screen.onNodeWithText("PCM · 16-bit · 48 kHz · Stereo").assertIsDisplayed()
            }
            assertEquals(if (youtube && (!parallel || rejectParts)) 1 else 0, source.fullRequests)
            if (rejectParts) assertTrue(source.parts.get() in 1..2)
            else assertEquals(if (parallel) 2 else 0, source.parts.get())
            if (youtube) assertEquals(parallel, runBlocking { app.settings.read()[Pref.fastDownload] })
            if (type != OriginalType.Aac) assertEquals(0, source.manifests.get())
            if (receipt.inMusic) {
                screen.waitUntil(15_000) { model.library.byId.containsKey(receipt.file.uri) }
                screen.onNodeWithText("Play now").assertIsDisplayed()
            }
            screen.onNode(isDialog()).captureFixture("$capture-saved")
            screen.onNodeWithText("Done").performClick()
            online(false)
            val local = if (receipt.inMusic) {
                val snapshot = runBlocking { app.catalog.snapshot() }
                assertTrue(snapshot.hasDownloads)
                collection(snapshot.items, "Downloads").single { it.uri == receipt.file.uri }
            } else Item(receipt.file)
            assertFalse(local.online)
            if (fresh) assertFalse(app.access().audio)
            screen.runOnIdle { model.play(listOf(local)) }
            runBlocking {
                withTimeout(12_000) {
                    app.engine.filterNotNull().first().transport.first {
                        it.playing && it.current?.uri == receipt.file.uri
                    }
                }
            }
        } finally {
            screen.runOnUiThread {
                app.engine.value?.player?.let { it.pause(); it.clearMediaItems() }
                download.cancel()
                search.disable()
                link.close()
            }
            published?.let { app.contentResolver.delete(it, null, null) }
            documents.forEach { it.delete() }
            rememberFast(initial[Pref.fastDownload])
            online(initial[Pref.online])
            app.catalog.scan(change = true)
        }
    }

    // Manual API 34 check only. Big Buck Bunny trailer, Blender Foundation, CC BY 3.0.
    // https://peach.blender.org/about/ — never upload the saved file as a test artifact.
    private fun checkYouTubeDownload(model: Model) {
        check(Build.VERSION.SDK_INT >= 29 && !app.access().audio)
        val selected = "youtube:GJVwbyAY4Sk"
        val file = runBlocking {
            withTimeout(180_000) {
                val offer = app.music.inspectAudio(selected)
                assertEquals(selected, offer.track.item.uri)
                app.saveToDevice(offer, null, { app.onlineEnabled }, app.music.saveAudio) {}
            }
        }
        try {
            online(false)
            assertFalse(app.access().audio)
            assertTrue(file.inMusic)
            assertTrue(file.file.duration in 31_000..35_000)
            assertTrue(file.file.size > 100_000)
            assertTrue(file.audio?.audio == true)
            screen.runOnUiThread { model.play(listOf(Item(file.file))) }
            runBlocking {
                withTimeout(12_000) {
                    app.engine.filterNotNull().first().transport.first {
                        it.playing && it.current?.uri == file.file.uri
                    }
                }
            }
            android.util.Log.i("SunaDownload", "Verified YouTube audio and local playback")
        } finally {
            screen.runOnUiThread { app.engine.value?.player?.clearMediaItems() }
            app.contentResolver.delete(file.file.uri.toUri(), null, null)
        }
    }

    // Separate manual check for a fixed CC0 test recording. No local metadata enters a request.
    private fun checkPublicDownload(model: Model) {
        check(Build.VERSION.SDK_INT >= 29 && !app.access().audio)
        val expectedBytes = 9_216_078L
        val source = runBlocking { withTimeout(45_000) { app.music.inspectAudio("audius:ygxPzlr") } }
        assertEquals(OriginalType.Wave, source.type)
        // Some Audius servers omit Content-Length on HEAD. Always check the saved file.
        if (source.bytes != -1L) assertEquals(expectedBytes, source.bytes)
        val engine = checkNotNull(app.engine.value)
        screen.runOnUiThread { model.play(listOf(source.track.item), start = 0, expand = false) }
        runBlocking {
            withTimeout(40_000) {
                engine.transport.first { it.playing && it.current?.uri == source.track.item.uri }
                engine.clock.first { it.position in 1_000..20_000 }
            }
        }
        screen.runOnUiThread { engine.seek(24_000) }
        runBlocking { withTimeout(30_000) { engine.clock.first { it.position in 25_000..45_000 } } }
        screen.runOnUiThread { engine.player.pause() }
        android.util.Log.i("SunaDownload", "Streamed and sought through the CC0 fixture")
        val id = screen.runOnUiThread {
            checkNotNull(app.downloads.enqueue(source, null, app.music::inspectAudio, app.music.saveAudio))
        }
        val file = runBlocking {
            val rows = withTimeout(75_000) { app.downloads.entries.first { rows -> rows.any { it.id == id && it.finished } } }
            val entry = rows.single { it.id == id }
            checkNotNull(entry.saved) { entry.message.orEmpty() }
        }
        val uri = file.file.uri.toUri()
        try {
            online(false)
            assertTrue(file.inMusic)
            assertEquals(expectedBytes, file.file.size)
            assertFalse(app.access().audio)
            assertEquals(48_000, file.audio?.rate)
            assertEquals(2, file.audio?.channels)
            assertEquals(16, file.audio?.bitDepth)
            val digest = MessageDigest.getInstance("SHA-256")
            checkNotNull(app.contentResolver.openInputStream(uri)).use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    digest.update(buffer, 0, count)
                }
            }
            assertEquals("22b9a49942b74ad117f8579bfcf5a89dea9d101e8094fc9633c0e44ae43fe085",
                digest.digest().joinToString("") { "%02x".format(it) })
            screen.runOnUiThread { model.play(listOf(Item(file.file))) }
            runBlocking {
                withTimeout(12_000) {
                    app.engine.filterNotNull().first().transport.first {
                        it.playing && it.current?.uri == file.file.uri
                    }
                }
            }
            android.util.Log.i("SunaDownload", "Verified the CC0 recording and started local playback")
        } finally {
            screen.runOnUiThread { app.engine.value?.player?.clearMediaItems() }
            app.contentResolver.delete(uri, null, null)
        }
    }
}
