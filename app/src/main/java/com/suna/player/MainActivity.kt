package com.suna.player

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.suna.player.playback.SessionLink
import com.suna.player.launcher.publishShortcuts
import com.suna.player.ui.Model
import com.suna.player.ui.Page
import com.suna.player.ui.SunaScreen

class MainActivity : ComponentActivity() {
    private val model: Model by viewModels()
    private lateinit var link: SessionLink

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        link = SessionLink(this)
        model.pip = isInPictureInPictureMode
        if (savedInstanceState == null) {
            handleShortcut(intent.action)
            (application as Suna).publishShortcuts()
        }
        setContent { SunaScreen(model) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent.action)
    }

    private fun handleShortcut(action: String?) {
        when (action) {
            "$packageName.SEARCH" -> model.home(Page.Search)
            "$packageName.FAVORITES" -> model.go(Page.Collection, "Favorites")
            "$packageName.LIBRARY" -> model.home(Page.Library)
            "$packageName.DOWNLOADS" -> if (model.route.page != Page.Transfers) model.go(Page.Transfers)
            "$packageName.LYRICS" -> model.openWidgetLyrics()
            "$packageName.MIX" -> model.go(Page.Widgets, "Quick mix")
        }
    }

    override fun onStart() {
        super.onStart()
        model.foreground(true)
    }
    override fun onResume() {
        super.onResume()
        model.refreshAccess()
    }
    override fun onStop() {
        model.foreground(false)
        super.onStop()
    }
    override fun onDestroy() {
        link.close()
        super.onDestroy()
    }

    private fun pipParams(auto: Boolean): PictureInPictureParams {
        val media = model.current?.media
        val aspect = if (media != null && media.height > 0)
            (media.width.toFloat() / media.height).coerceIn(.43f, 2.35f) else 16 / 9f
        val frame = android.graphics.Rect()
        val params = PictureInPictureParams.Builder().setAspectRatio(Rational((aspect * 100).toInt(), 100))
        if (window.decorView.getGlobalVisibleRect(frame)) params.setSourceRectHint(frame)
        if (android.os.Build.VERSION.SDK_INT >= 31) params.setAutoEnterEnabled(auto)
        return params.build()
    }

    fun configurePip(auto: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            setPictureInPictureParams(pipParams(auto))
        }
    }

    fun pictureInPicture() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            model.catalog.report("Picture-in-picture is unavailable on this device")
            return
        }
        val params = pipParams(false)
        if (!runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)) {
            model.catalog.report("Allow picture-in-picture for Suna in Android settings")
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        model.pip = isInPictureInPictureMode
    }
}
