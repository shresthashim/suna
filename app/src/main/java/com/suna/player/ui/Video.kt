package com.suna.player.ui

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.suna.player.MainActivity
import com.suna.player.R
import com.suna.player.data.Pref
import com.suna.player.design.*
import com.suna.player.domain.formatTime
import kotlinx.coroutines.delay
import kotlin.math.*

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoSurface(modifier: Modifier, ratio: Int) {
    val model = ui
    val engine = model.engine ?: return
    val context = LocalActivity.current as MainActivity
    val page = model.route.page
    val owner = remember { page }
    val token = remember { Any() }
    val active = owner == page
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(engine, life, active) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (active && event == androidx.lifecycle.Lifecycle.Event.ON_START) engine.videoSurface(true, token)
            if (active && event == androidx.lifecycle.Lifecycle.Event.ON_STOP) engine.videoSurface(false, token)
        }
        if (active) life.lifecycle.addObserver(observer)
        onDispose {
            life.lifecycle.removeObserver(observer)
            if (active) engine.videoSurface(false, token)
        }
    }
    DisposableEffect(engine, model.state.playing, active) {
        val keep = active && model.state.playing
        if (keep) context.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (keep) context.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    if (active) Box(modifier.testTag("video-frame")) {
        AndroidView(factory = {
        PlayerView(it).apply {
            useController = false
            player = engine.player
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        }
    }, modifier = Modifier.fillMaxSize(), update = { playerView ->
        playerView.resizeMode = when (ratio) {
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }, onRelease = { it.player = null })
    }
}

@Composable
fun VideoPlayer() {
    val model = ui
    val engine = model.engine ?: return
    val context = LocalActivity.current as MainActivity
    val window = context.window
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var shown by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var ratio by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var interaction by remember { mutableIntStateOf(0) }
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val state = model.state
    val gestures = model.options[Pref.gestures]
    val auto = model.options[Pref.autoPip] && state.playing && !state.listen
    DisposableEffect(context, auto, state.current?.uri) {
        context.configurePip(auto)
        onDispose { context.configurePip(false) }
    }
    BackHandler(locked) { shown = true; interaction++ }
    LaunchedEffect(state.current?.video, state.listen) {
        if (model.route.page == Page.Video && (state.current?.video != true || state.listen)) model.back()
    }
    LaunchedEffect(shown, state.playing, interaction, model.panel) {
        if (shown && state.playing && model.panel == null) {
            delay(4200)
            shown = false
        }
    }
    LaunchedEffect(message) { if (message.isNotEmpty()) { delay(1100); message = "" } }
    DisposableEffect(window) {
        val initialOrientation = context.requestedOrientation
        val brightness = window.attributes.screenBrightness
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.hide(WindowInsetsCompat.Type.systemBars())
        bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            context.requestedOrientation = initialOrientation
            window.attributes = window.attributes.apply { screenBrightness = brightness }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VideoSurface(Modifier.fillMaxSize(), ratio)
        if (model.pip) return@Box
        Box(Modifier.fillMaxSize()
            .semantics { contentDescription = "Video"; onClick("Toggle controls") { shown = !shown; true } }
            .pointerInput(locked, gestures) {
                detectTapGestures(onTap = { shown = !shown; interaction++ }, onDoubleTap = { tap ->
                    if (!locked && gestures) {
                        engine.skip(if (tap.x < size.width/2) -1 else 1)
                        message = formatTime(engine.player.currentPosition)
                    }
                })
            }.pointerInput(locked, gestures) {
                if (locked || !gestures) return@pointerInput
                var value = 0f
                var amount = 0f
                var start = 0L
                var seek = 0L
                var left = true
                var axis = 0
                val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                detectDragGestures(onDragStart = {
                    axis = 0
                    amount = 0f
                    left = it.x < size.width / 2
                    value = if (left) window.attributes.screenBrightness.takeIf { it >= 0f } ?: .5f
                        else audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat()
                    start = engine.player.currentPosition
                    interaction++
                }, onDragEnd = { if (axis == 1) engine.seek(seek) }) { event, delta ->
                    event.consume()
                    if (axis == 0) axis = if (abs(delta.x) > abs(delta.y)) 1 else 2
                    if (axis == 1) {
                        amount += delta.x / size.width
                        seek = (start + amount * 90_000).toLong().coerceIn(0, engine.clock.value.duration.coerceAtLeast(0))
                        message = formatTime(seek)
                    } else {
                        amount -= delta.y / size.height
                        val level = (value + amount).coerceIn(0f, 1f)
                        if (left) {
                            window.attributes = window.attributes.apply { screenBrightness = level.coerceAtLeast(.02f) }
                            message = "Brightness " + (level * 100).roundToInt() + "%"
                        } else {
                            try {
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * maxVolume).roundToInt(), 0)
                                message = "Volume " + (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxVolume) + "%"
                            } catch (_: SecurityException) {
                                message = "Use the device volume keys"
                            }
                        }
                    }
                }
            })
        if (shown) {
            if (locked) {
                Action(R.drawable.ic_unlock, "Unlock controls", Modifier.align(Alignment.CenterEnd)
                    .padding(16.dp).background(Ink.copy(alpha = .8f), RoundedCornerShape(18.dp)),
                    tint = Paper) {
                    locked = false
                    interaction++
                    context.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            } else Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .44f))
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_back, "Exit full screen", tint = Paper, click = model::back)
                    Line(state.current?.title.orEmpty(), Modifier.weight(1f), color = Paper)
                    Action(R.drawable.ic_pip, "Picture in picture", tint = Paper) { context.pictureInPicture() }
                    Action(R.drawable.ic_headphones, "Listen only", tint = Paper) { engine.listen(true) }
                    Action(R.drawable.ic_lock, "Lock controls", tint = Paper) {
                        locked = true; interaction++
                        context.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_previous, "Previous", size = 32.dp, tint = Paper) { engine.previous(); interaction++ }
                    PlayButton(state.playing, 64.dp, state.loading, Paper, Ink) { engine.toggle(); interaction++ }
                    Action(R.drawable.ic_next, "Next", size = 32.dp, tint = Paper) { engine.next(); interaction++ }
                }
                SeekBar(engine, video = true)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Action(R.drawable.ic_ratio, "Change aspect ratio", tint = Paper) {
                        ratio = (ratio + 1) % 3
                        message = listOf("Fit", "Crop", "Stretch")[ratio]
                        interaction++
                    }
                    Action(R.drawable.ic_lyrics, "Audio and subtitles", tint = Paper) { model.panel = Panel.Tracks }
                    androidx.compose.material3.TextButton({ model.panel = Panel.Speed }) {
                        Text(speedLabel(model.options[Pref.speed]), color = Paper)
                    }
                    Action(R.drawable.ic_rotate, "Rotate video", tint = Paper) {
                        context.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        interaction++
                    }
                    Action(R.drawable.ic_more, "Advanced controls", tint = Paper) { model.panel = Panel.Advanced }
                }
            }
        }
        if (message.isNotBlank()) Text(message, Modifier.align(Alignment.TopCenter).padding(top = 72.dp)
            .background(Ink.copy(alpha = .86f), RoundedCornerShape(16.dp)).padding(16.dp), color = Paper)
    }
}
