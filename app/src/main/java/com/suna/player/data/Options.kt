package com.suna.player.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import java.io.IOException

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Setting<T>(val key: Preferences.Key<T>, val initial: T)
private fun flag(name: String, default: Boolean = false) = Setting(booleanPreferencesKey(name), default)
private fun text(name: String, default: String = "") = Setting(stringPreferencesKey(name), default)
private fun number(name: String, default: Int = 0) = Setting(intPreferencesKey(name), default)
private fun names(name: String) = Setting(stringSetPreferencesKey(name), emptySet<String>())

object Pref {
    val welcomed = flag("welcomed")
    val asked = flag("requested")
    val theme = text("theme", "Dark")
    val accent = text("accent", "Ember")
    val tint = flag("artTint", true)
    val gestures = flag("gestures", true)
    val haptics = flag("haptics", true)
    val motion = flag("motion", true)
    val labels = flag("labels", true)
    val grid = flag("grid")
    val sort = text("sort", "Newest")
    val homeHidden = names("homeHidden")
    val minDuration = number("minDuration")
    val hidden = flag("showHidden")
    val folders = names("trees")
    val excluded = names("excluded")
    val duplicates = flag("mergeDuplicates", true)
    val observe = flag("observe", true)
    val audioOnly = flag("listen")
    val remember = flag("resume", true)
    val history = flag("record", true)
    val dailyReplay = flag("dailyReplay")
    val online = flag("online")
    val languages = names("songLanguages")
    val wifiDownloads = flag("wifiDownloads")
    val fastDownload = flag("fastDownload")
    val skip = number("seekStep", 10)
    val pauseOnLoss = flag("pauseOnLoss")
    val smart = flag("smartShuffle")
    val autoplay = flag("autoplay")
    val quickMix = text("quickMix", DAILY)
    val speed = number("speed", 100)
    val pitch = number("pitch", 100)
    val fade = number("fade")
    val crossfade = number("crossfade")
    val visualizer = flag("visualizer")
    val spatial = flag("spatial")
    val sound = text("sound")
    val profiles = names("profiles")
    val headset = text("headset")
    val searches = text("recent")
    val savedArtists = names("artists")
    val savedAlbums = names("albums")
    val autoPip = flag("autoPip")
    val subtitles = flag("subtitles", true)
    val powerSave = flag("powerSave")
}

class Options(private val data: Preferences = emptyPreferences()) {
    operator fun <T> get(pref: Setting<T>): T = data[pref.key] ?: pref.initial
}

class Settings(context: Context, scope: CoroutineScope) {
    private val store = context.dataStore
    private val persisted = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::Options)
    val values = persisted.stateIn(scope, SharingStarted.Eagerly, null)

    // A scan requested just after a folder grant must see the committed value.
    suspend fun read(): Options = persisted.first()
    suspend fun <T> set(pref: Setting<T>, value: T) {
        store.edit {
            it[pref.key] = value
            if (pref == Pref.history && value == false) it[Pref.dailyReplay.key] = false
            // A second volume envelope on top of a real overlap would mute the incoming track.
            if (pref == Pref.fade && value != 0) it[Pref.crossfade.key] = 0
            if (pref == Pref.crossfade && value != 0) it[Pref.fade.key] = 0
        }
    }
    suspend fun rememberSearch(term: String) {
        val clean = term.lineSequence().firstOrNull()?.trim()?.take(100).orEmpty()
        if (clean.isEmpty()) return
        store.edit {
            if (it[Pref.history.key] == false) return@edit
            val old = it[Pref.searches.key].orEmpty().lines().filter(String::isNotBlank)
            it[Pref.searches.key] = (listOf(clean) + old).distinct().take(8).joinToString("\n")
        }
    }

    suspend fun toggle(pref: Setting<Set<String>>, value: String) {
        store.edit {
            val old = it[pref.key] ?: pref.initial
            it[pref.key] = if (value in old) old - value else old + value
        }
    }
}
