package com.suna.player.ui

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clipToBounds
import androidx.media3.common.Player
import androidx.media3.common.text.CueGroup
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.compose.state.PresentationState
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.suna.player.MainActivity
import com.suna.player.R
import com.suna.player.data.Pref
import com.suna.player.design.*
import com.suna.player.domain.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.*

// Media3 removes a Player.Listener when observe is cancelled. Keep that cleanup on
// the same looper as registration, even if the composition is disposed from a test dispatcher.
@androidx.annotation.OptIn(UnstableApi::class)
internal suspend fun PresentationState.observeOnMain(player: Player) {
    withContext(Dispatchers.Main.immediate) { observe(player) }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoSurface(modifier: Modifier, ratio: Int, owner: Page, controls: Boolean = false, thumbnail: Art? = null) {
    val model = ui
    val engine = model.engine ?: return
    val context = LocalActivity.current as MainActivity
    val page = model.route.page
    val token = remember { Any() }
    if (owner != page || model.state.listen) return
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(engine, life) {
        var started = false
        // A composed host can still be waiting for an Android surface. Enabling the decoder
        // before the surface is sized can leave it rendering into the old placeholder.
        fun bind() {
            val size = engine.player.surfaceSize
            engine.videoSurface(started && size.width > 0 && size.height > 0, token)
        }
        val listener = object : Player.Listener {
            override fun onSurfaceSizeChanged(width: Int, height: Int) = bind()
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> { started = true; bind() }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> { started = false; bind() }
                else -> Unit
            }
        }
        engine.player.addListener(listener)
        life.lifecycle.addObserver(observer)
        onDispose {
            life.lifecycle.removeObserver(observer)
            engine.player.removeListener(listener)
            engine.videoSurface(false, token, dispose = true)
        }
    }
    DisposableEffect(engine, model.state.playing) {
        val keep = model.state.playing
        if (keep) context.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (keep) context.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val player = engine.player
    val presentation = remember(player) { PresentationState() }
    LaunchedEffect(presentation) { presentation.observeOnMain(player) }
    val poster = presentation.coverSurface
    Box(modifier.testTag(if (poster) "video-poster" else "video-frame").clipToBounds(),
        contentAlignment = Alignment.Center) {
        var captions by remember(player) { mutableStateOf(player.currentCues.cues) }
        DisposableEffect(player) {
            val listener = object : Player.Listener {
                override fun onCues(cueGroup: CueGroup) { captions = cueGroup.cues }
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
        val bounds = presentation.videoSizeDp
        val scale = when (ratio) {
            1 -> ContentScale.Crop
            2 -> ContentScale.FillBounds
            else -> ContentScale.Fit
        }
        // The small preview is clipped, scrollable and animated. Fullscreen keeps a direct surface.
        PlayerSurface(
            player = player,
            modifier = Modifier.resizeWithContentScale(scale, bounds),
            surfaceType = if (owner == Page.Video) SURFACE_TYPE_SURFACE_VIEW else SURFACE_TYPE_TEXTURE_VIEW,
        )
        if (poster) {
            val item = model.current
            val file = item?.media
            val preview = if (file != null && file.width > 0 && file.height > 0)
                androidx.compose.ui.geometry.Size(file.width.toFloat(), file.height.toFloat()) else bounds
            val artwork = thumbnail ?: rememberArt(item, 1024)
            if (artwork.bitmap != null) Cover(item, Modifier.resizeWithContentScale(scale, preview), 0.dp, art = artwork)
        }
        if (!poster && captions.isNotEmpty() && model.options[Pref.subtitles]) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val height = if (bounds != null && scale == ContentScale.Fit)
                    minOf(maxHeight, maxWidth * (bounds.height / bounds.width)) else maxHeight
                val letterbox = (maxHeight - height) / 2
                // Timed-text cues can set their own baseline. Reserve the controls' space in
                // the actual subtitle viewport so those cues also stay above the seek bar.
                val reserve = if (controls) (118.dp - letterbox).coerceIn(0.dp, height * .46f) else 0.dp
                val captioning = remember(context) {
                    context.getSystemService(android.view.accessibility.CaptioningManager::class.java)
                }
                val font = if (owner == Page.Player) 13f else if (maxWidth >= 600.dp) 20f else 17f
                val scaleText = captioning?.takeIf { it.isEnabled }?.fontScale ?: 1f
                AndroidView({ SubtitleView(it).apply { setUserDefaultStyle() } },
                    Modifier.fillMaxWidth().height(height).padding(bottom = reserve), update = {
                        it.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, font * scaleText)
                        it.setCues(captions)
                    })
            }
        }
        val unsupported = poster && player.playbackState == Player.STATE_READY &&
            !player.currentTracks.isEmpty && !player.currentTracks.isTypeSupported(androidx.media3.common.C.TRACK_TYPE_VIDEO)
        if (unsupported) {
            Text("No supported video track", color = Paper,
                modifier = Modifier.background(Ink.copy(alpha = .84f), RoundedCornerShape(14.dp)).padding(12.dp))
        } else if ((model.state.loading || (poster && model.state.playing)) && !controls && model.state.error == null) {
            var indicate by remember(model.current?.uri) { mutableStateOf(false) }
            LaunchedEffect(model.current?.uri) {
                delay(550)
                indicate = true
            }
            if (indicate) androidx.compose.material3.CircularProgressIndicator(color = Paper, modifier = Modifier.size(36.dp))
        }
    }
}

// Android controls the display orientation in multi-window mode and on large
// displays from Android 16. The controls can still lock independently there.
internal fun videoOrientation(
    sdk: Int, smallestWidthDp: Int, multiWindow: Boolean, locked: Boolean, choice: Int,
): Int? = when {
    multiWindow || (sdk >= 36 && smallestWidthDp >= 600) -> null
    locked -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
    else -> choice
}

@Composable
fun VideoPlayer() {
    val model = ui
    val engine = model.engine ?: return
    val context = LocalActivity.current as MainActivity
    val window = context.window
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val initialOrientation = remember(context) { context.requestedOrientation }
    var choice by remember(context) { mutableIntStateOf(initialOrientation) }
    var shown by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    val orientation = videoOrientation(Build.VERSION.SDK_INT, configuration.smallestScreenWidthDp,
        context.isInMultiWindowMode, locked, choice)
    LaunchedEffect(context, orientation) {
        val target = orientation ?: initialOrientation
        if (context.requestedOrientation != target) context.requestedOrientation = target
    }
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
        val brightness = window.attributes.screenBrightness
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.hide(WindowInsetsCompat.Type.systemBars())
        bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            if (context.requestedOrientation != initialOrientation) context.requestedOrientation = initialOrientation
            window.attributes = window.attributes.apply { screenBrightness = brightness }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VideoSurface(Modifier.fillMaxSize(), ratio, Page.Video, shown && !locked && !model.pip)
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
                val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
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
                }
            } else Column(Modifier.fillMaxSize().background(MediaColors.videoScrim)
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_back, "Exit full screen", tint = Paper, click = model::back)
                    Line(state.current?.title.orEmpty(), Modifier.weight(1f), color = Paper)
                    Action(R.drawable.ic_pip, "Picture in picture", tint = Paper) { context.pictureInPicture() }
                    Action(R.drawable.ic_headphones, "Listen only", tint = Paper) { engine.listen(true) }
                    Action(R.drawable.ic_lock, "Lock controls", tint = Paper) {
                        locked = true
                        interaction++
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Action(R.drawable.ic_previous, "Previous", size = 32.dp, tint = Paper) { engine.previous(); interaction++ }
                    PlayButton(state.showPause, 64.dp, state.loading, Paper, Ink) { engine.toggle(); interaction++ }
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
                    if (orientation != null) {
                        Action(R.drawable.ic_rotate, "Rotate video", tint = Paper) {
                            choice = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            interaction++
                        }
                    }
                    Action(R.drawable.ic_more, "Advanced controls", tint = Paper) { model.panel = Panel.Advanced }
                }
            }
        }
        if (message.isNotBlank()) Row(Modifier.align(Alignment.TopCenter).padding(top = 72.dp)
            .background(Ink.copy(alpha = .86f), RoundedCornerShape(16.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (message.startsWith("Volume")) Glyph(R.drawable.ic_volume, tint = Paper)
            Text(message, color = Paper)
        }
    }
}
