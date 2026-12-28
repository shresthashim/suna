package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.suna.player.R
import com.suna.player.data.Pref
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.playback.*
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun Meter() {
    val model = ui
    val engine = model.engine ?: return
    val bars = remember { FloatArray(48) }
    var cursor by remember { mutableIntStateOf(0) }
    val active = model.state.playing
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(active, engine, lifecycle) {
        if (!active) {
            bars.fill(0f)
            cursor = 0
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val owner = Any()
            engine.meterVisible(owner, true)
            try {
                while (true) {
                    bars[cursor] = engine.pipeline.level
                    cursor = (cursor + 1) % bars.size
                    delay(66)
                }
            } finally {
                engine.meterVisible(owner, false)
            }
        }
    }
    val tint = colors.primary
    Canvas(Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "Recent audio levels" }) {
        val step = size.width / 48f
        for (i in 0 until 48) {
            val level = if (active) bars[(cursor + i) % bars.size] else 0f
            val x = step * (i + .5f)
            val h = level * size.height * .42f + 1f
            drawLine(tint.copy(alpha = .36f + level * .64f), Offset(x, center.y - h),
                Offset(x, center.y + h), step * .45f, StrokeCap.Round)
        }
    }
}

@Composable
fun SoundScreen() {
    val model = ui
    val options = model.options
    val engine = model.engine
    var sound by remember { mutableStateOf(Sound.parse(options[Pref.sound])) }
    val headset = options[Pref.headset].isNotEmpty() && model.state.route.headphones
    LaunchedEffect(options[Pref.sound], options[Pref.headset], headset) {
        sound = Sound.parse(if (headset) options[Pref.headset] else options[Pref.sound])
    }
    fun apply(value: Sound, save: Boolean = true) {
        sound = value
        engine?.pipeline?.sound = value
        if (save) model.set(if (headset) Pref.headset else Pref.sound, value.pack())
    }
    val profiles = options[Pref.profiles].sorted()
    Column(Modifier.fillMaxSize()) {
        Header("Equalizer", model::back) {
            Action(R.drawable.ic_refresh, "Reset equalizer") { apply(Sound()) }
            Action(R.drawable.ic_more, "Manage presets") { model.panel = Panel.Presets }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            SwitchLine("Audio processing", sound.enabled,
                if (headset) "Headphone profile" else "On compatible mono and stereo audio") {
                apply(sound.copy(enabled = it))
            }
            if (model.showMeter) Box(Modifier.padding(horizontal = edge)) { Meter() }
            LazyRow(contentPadding = PaddingValues(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets.keys.toList()) { name ->
                    Pill(name, sound.preset == name) { apply(sound.copy(enabled = true, bands = presets.getValue(name))) }
                }
                items(profiles) { entry ->
                    val profile = Sound.parse(entry.substringAfter('|'))
                    Pill(entry.substringBefore('|'), sound == profile) { apply(profile.copy(enabled = true)) }
                }
                if (sound.preset == "Custom") item { Pill("Save custom", false, R.drawable.ic_plus) { savePreset(model, sound) } }
            }
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp)).background(colors.surfaceContainer).padding(vertical = 16.dp)) {
                val minimum = maxOf(48.dp, 32.dp * LocalDensity.current.fontScale)
                val across = (maxWidth / minimum).toInt().coerceIn(1, frequencies.size)
                val slot = maxWidth / across
                val bands = rememberScrollState()
                val indicator = colors.primary
                val track = colors.outlineVariant
                Row(Modifier.horizontalScroll(bands).padding(bottom = if (across < frequencies.size) 16.dp else 0.dp)) {
                    frequencies.forEachIndexed { index, hz ->
                        Band(hz, sound.bands[index], Modifier.width(slot)) { value, done ->
                            apply(sound.copy(enabled = true,
                                bands = sound.bands.toMutableList().apply { set(index, value) }), done)
                        }
                    }
                }
                if (across < frequencies.size) {
                    Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp).height(3.dp)) {
                        val total = bands.maxValue.toFloat().coerceAtLeast(1f)
                        val visible = bands.viewportSize.toFloat()
                        val width = size.width * (visible / (total + visible))
                        val x = (size.width - width) * bands.value / total
                        drawLine(track, Offset(0f, center.y), Offset(size.width, center.y), size.height, StrokeCap.Round)
                        drawLine(indicator, Offset(x, center.y), Offset(x + width, center.y), size.height, StrokeCap.Round)
                    }
                }
            }
            Adjust("Preamp", sound.preamp, -12..6, " dB") { v, end -> apply(sound.copy(preamp = v, enabled = true), end) }
            Adjust("Bass", sound.bass, -6..6, " dB") { v, end -> apply(sound.copy(bass = v, enabled = true), end) }
            Adjust("Treble", sound.treble, -6..6, " dB") { v, end -> apply(sound.copy(treble = v, enabled = true), end) }
            Adjust("Loudness", sound.loudness, 0..6, " dB") { v, end -> apply(sound.copy(loudness = v, enabled = true), end) }
            Adjust("Balance", sound.balance, -100..100, "", label = {
                when { it == 0 -> "Center"; it < 0 -> "Left " + -it; else -> "Right $it" }
            }) { v, end -> apply(sound.copy(balance = v, enabled = true), end) }
            Adjust("Stereo width", sound.width, 0..160, "%") { v, end -> apply(sound.copy(width = v, enabled = true), end) }
            SwitchLine("Normalize volume", sound.normalize, "Use ReplayGain tags or gently reduce sustained high levels") {
                apply(sound.copy(normalize = it, enabled = true))
            }
            if (engine != null) {
                val support by engine.spatial.status.collectAsStateWithLifecycle()
                support?.let { spatial ->
                    if (spatial.supported || options[Pref.spatial]) {
                        SwitchLine("Allow spatial audio", options[Pref.spatial], spatial.detail) {
                            model.set(Pref.spatial, it)
                        }
                    } else {
                        Small(spatial.detail, Modifier.padding(horizontal = edge, vertical = 10.dp), max = 3)
                    }
                }
            }
            SwitchLine("Show audio levels", options[Pref.visualizer],
                if (model.state.savingPower(options)) "Paused while battery saver is on"
                else "Uses decoded audio. No microphone needed.") {
                model.set(Pref.visualizer, it)
            }
            RowAction("Save as preset", R.drawable.ic_plus) { savePreset(model, sound) }
            RowAction(if (options[Pref.headset].isEmpty()) "Save a headphone profile" else "Remove headphone profile",
                R.drawable.ic_headphones, "Apply these settings when playback is routed to headphones or Bluetooth audio") {
                if (options[Pref.headset].isEmpty()) model.set(Pref.headset, sound.pack())
                else model.request = Request("Remove headphone profile?", "Suna will use your regular settings on headphones.",
                    button = "Remove") { model.set(Pref.headset, "") }
            }
            if (model.state.playing && engine?.pipeline?.supported == false)
                Small("Effects are unavailable on this audio path.", Modifier.padding(edge), max = 4)
        }
    }
}

fun savePreset(model: Model, sound: Sound) {
    model.panel = null
    model.request = Request("Save preset", "Preset name", "") { name ->
        val title = name.replace('|', ' ').trim()
        val old = model.options[Pref.profiles]
        if (title.isBlank() || old.any { it.substringBefore('|').equals(title, true) } ||
            presets.keys.any { it.equals(title, true) }) model.catalog.report("Choose a different preset name")
        else model.set(Pref.profiles, old + (title + "|" + sound.pack()))
    }
}

@Composable
private fun Band(hz: Int, value: Int, modifier: Modifier, edit: (Int, Boolean) -> Unit) {
    val active = colors.primary
    val neutral = colors.outlineVariant
    val currentEdit by rememberUpdatedState(edit)
    val name = if (hz < 1000) hz.toString() else (hz / 1000).toString() + "k"
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (value > 0) "+$value" else "$value", color = if (value != 0) active else colors.onSurfaceVariant,
            style = type.bodySmall, modifier = Modifier.clearAndSetSemantics {})
        Canvas(Modifier.fillMaxWidth().height(184.dp).onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val increment = when (event.key) {
                Key.DirectionUp -> 1
                Key.DirectionDown -> -1
                else -> return@onKeyEvent false
            }
            currentEdit((value + increment).coerceIn(-8, 8), true)
            true
        }.focusable().semantics {
            contentDescription = "$hz hertz"
            stateDescription = "$value decibels"
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), -8f..8f, 15)
            setProgress { currentEdit(it.roundToInt().coerceIn(-8, 8), true); true }
        }.pointerInput(hz) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val gap = 16.dp.toPx()
                fun at(y: Float) = (8 - (y - gap) / (size.height - 2 * gap) * 16).roundToInt().coerceIn(-8,8)
                var last: Int? = null
                while (true) {
                    val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (pointer.isConsumed) break
                    if (!pointer.pressed) {
                        pointer.consume()
                        currentEdit(at(pointer.position.y), true)
                        return@awaitEachGesture
                    }
                    if (last == null) {
                        val delta = pointer.position - down.position
                        if (delta.getDistance() < viewConfiguration.touchSlop) continue
                        // Give a horizontal gesture to the band strip before applying any gain.
                        if (abs(delta.x) >= abs(delta.y)) return@awaitEachGesture
                    }
                    pointer.consume()
                    val next = at(pointer.position.y)
                    if (next != last) currentEdit(next, false)
                    last = next
                }
                last?.let { currentEdit(it, true) }
            }
        }) {
            val gap = 16.dp.toPx()
            val y = center.y - value * (size.height - 2 * gap) / 16f
            drawLine(neutral, Offset(center.x, gap), Offset(center.x, size.height - gap), 4.dp.toPx(), StrokeCap.Round)
            drawLine(active, center, Offset(center.x, y), 4.dp.toPx(), StrokeCap.Round)
            drawCircle(active, 8.dp.toPx(), Offset(center.x, y))
        }
        Text(name, Modifier.clearAndSetSemantics {}, style = type.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun Adjust(title: String, value: Int, range: IntRange, suffix: String,
    label: (Int) -> String = { "$it$suffix" }, change: (Int, Boolean) -> Unit) {
    var draft by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = edge).padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Line(title, Modifier.weight(1f))
            Line(label(draft ?: value), style = type.titleSmall, color = colors.primary)
        }
        val slider = remember(range) { SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat()) }
        LaunchedEffect(draft, value) { slider.value = (draft ?: value).toFloat() }
        Slider(slider, {
            val v = it.roundToInt()
            if (v != draft) { draft = v; change(v, false) }
        }, modifier = Modifier.semantics {
            contentDescription = title; stateDescription = label(draft ?: value)
        }, onValueChangeFinished = { change(draft ?: value, true); draft = null },
            track = { state ->
                val tint = colors.primary
                val line = colors.outlineVariant
                Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                    val centerY = center.y
                    val point = size.width * (state.value - range.first) / (range.last - range.first)
                    drawLine(line, Offset(0f, centerY), Offset(size.width, centerY), size.height, StrokeCap.Round)
                    drawLine(tint, Offset(0f, centerY), Offset(point, centerY), size.height, StrokeCap.Round)
                }
            },
            thumb = { Box(Modifier.size(16.dp).background(colors.primary, CircleShape)) })
    }
}
