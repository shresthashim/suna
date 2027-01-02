package com.suna.player

import android.app.Application
import android.content.ComponentCallbacks2
import android.os.StrictMode
import androidx.room.Room
import com.suna.player.data.Catalog
import com.suna.player.data.Pref
import com.suna.player.data.Settings
import com.suna.player.data.SunaDatabase
import com.suna.player.design.Artwork
import com.suna.player.design.CoverDisk
import java.io.File
import com.suna.player.downloads.DownloadQueue
import com.suna.player.launcher.WidgetPublisher
import com.suna.player.online.MusicServices
import com.suna.player.playback.Engine
import com.suna.player.playback.PlaybackWriter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

class Suna : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _engine = MutableStateFlow<Engine?>(null)
    val engine = _engine.asStateFlow()

    // PlaybackService owns the engine lifetime. Screens and widgets only observe it.
    internal fun publishEngine(value: Engine?) {
        _engine.value = value
    }

    @Volatile internal var onlineSession = 0L
        private set
    internal val covers by lazy { CoverDisk(File(cacheDir, "online-art")) }
    internal val downloads by lazy { DownloadQueue(this) }
    val widgets by lazy { WidgetPublisher(this) }
    val settings by lazy { Settings(this, scope) }
    internal val onlineEnabled get() = settings.values.value?.get(Pref.online) == true
    internal val music by lazy {
        MusicServices({ cacheDir }) { onlineEnabled }
    }
    internal val audius get() = music.audius
    val catalog by lazy {
        Catalog(this, Room.databaseBuilder(this, SunaDatabase::class.java, "library.db").build(), settings, scope)
    }
    internal val playbackWriter by lazy { PlaybackWriter(scope, catalog) }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        Artwork.trim(hidden = level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            var usedOnline = false
            settings.values.filterNotNull().map { it[Pref.online] }.distinctUntilChanged().collect { enabled ->
                if (!enabled) {
                    onlineSession++
                    if (usedOnline) {
                        music.clear()
                        Artwork.trim(hidden = true)
                        // Open a paused journal from a previous process so opt-out clears it too.
                        downloads.clear()
                    }
                    launch(Dispatchers.IO) { covers.clear() }
                }
                usedOnline = enabled
            }
        }
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites()
                .detectNetwork().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects()
                .detectLeakedSqlLiteObjects().penaltyLog().build())
        }
    }
}
