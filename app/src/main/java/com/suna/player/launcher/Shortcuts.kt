package com.suna.player.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Canvas
import android.graphics.drawable.Icon
import androidx.core.graphics.createBitmap
import com.suna.player.MainActivity
import com.suna.player.R
import com.suna.player.Suna
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal enum class Shortcut(val label: Int, val glyph: Int) {
    SEARCH(R.string.shortcut_search, R.drawable.ic_search),
    FAVORITES(R.string.shortcut_favorites, R.drawable.ic_liked),
    LIBRARY(R.string.shortcut_library, R.drawable.ic_library),
}

internal fun Context.launchIntent(destination: String) = Intent(this, MainActivity::class.java)
    .setAction("$packageName.$destination")
    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

// Generic destinations keep track names, artwork and listening history off the shortcut list.
internal fun Suna.publishShortcuts() {
    scope.launch(Dispatchers.IO) {
        val manager = getSystemService(ShortcutManager::class.java) ?: return@launch
        try {
            val shortcuts = Shortcut.entries.take(manager.maxShortcutCountPerActivity)
            val labels = shortcuts.associate { it.name to getString(it.label) }
            if (manager.dynamicShortcuts.associate { it.id to it.shortLabel.toString() } == labels ||
                manager.isRateLimitingActive) return@launch
            manager.dynamicShortcuts = shortcuts.mapIndexed { index, action ->
                val image = createBitmap(144, 144)
                val canvas = Canvas(image)
                canvas.drawColor(getColor(R.color.ink))
                getDrawable(action.glyph)?.mutate()?.apply {
                    setTint(getColor(R.color.sun))
                    setBounds(41, 41, 103, 103)
                    draw(canvas)
                }
                ShortcutInfo.Builder(this@publishShortcuts, action.name)
                    .setShortLabel(getString(action.label))
                    .setRank(index)
                    .setIcon(Icon.createWithAdaptiveBitmap(image))
                    .setIntent(launchIntent(action.name))
                    .build()
            }
        } catch (e: IllegalStateException) {
            // The user's credential-protected shortcut store can still be locked.
            android.util.Log.i("Suna", "Launcher shortcuts unavailable while locked")
        }
    }
}
