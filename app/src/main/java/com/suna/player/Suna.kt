package com.suna.player

import android.app.Application
import android.content.ComponentCallbacks2
import android.os.StrictMode
import androidx.room.Room
import com.suna.player.data.Catalog
import com.suna.player.data.Settings
import com.suna.player.data.Pref
import com.suna.player.online.MusicServices
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import com.suna.player.data.SunaDatabase
import com.suna.player.design.Artwork
import com.suna.player.playback.Engine
import com.suna.player.launcher.WidgetPublisher
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class Suna : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val engine = MutableStateFlow<Engine?>(null)
    val widgets by lazy { WidgetPublisher(this) }
    val settings by lazy { Settings(this, scope) }
    internal val onlineEnabled get() = settings.values.value?.get(Pref.online) == true
    internal val music by lazy {
        MusicServices { onlineEnabled }.also { services ->
            scope.launch {
                settings.values.filterNotNull().map { it[Pref.online] }.distinctUntilChanged().collect {
                    if (!it) services.clear()
                }
            }
        }
    }
    internal val audius get() = music.audius
    val catalog by lazy {
        Catalog(this, Room.databaseBuilder(this, SunaDatabase::class.java, "library.db").build(), settings, scope)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        Artwork.trim(hidden = level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites()
                .detectNetwork().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects()
                .detectLeakedSqlLiteObjects().penaltyLog().build())
        }
    }
}
