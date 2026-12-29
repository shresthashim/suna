package com.suna.player.ui

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.widget.RemoteViews
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.launcher.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val pickerHint = "Touch and hold the home screen, choose Widgets, then find Suna."

@Composable
internal fun WidgetsScreen(initial: String) {
    val model = ui
    val app = model.app
    var style by rememberSaveable(initial) {
        mutableStateOf(WidgetStyle.entries.firstOrNull { it.title == initial } ?: WidgetStyle.Artwork)
    }
    val manager = remember { AppWidgetManager.getInstance(app) }
    var canPin by remember { mutableStateOf(manager?.isRequestPinAppWidgetSupported == true) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val source = model.options[Pref.quickMix]
    val mix by produceState<QuickMix?>(null, style, source, model.library, model.mixes, model.entries) {
        value = if (style == WidgetStyle.QuickMix) {
            val library = model.library
            val playlist = model.mixes.find { it.id == source }
            val entries = model.entries[source].orEmpty()
            withContext(Dispatchers.Default) { library.quickMix(source, playlist, entries) }
        } else null
    }
    val item = if (style == WidgetStyle.QuickMix) mix?.tracks?.firstOrNull()
        else model.current ?: model.library.items.firstOrNull()
    val art = rememberArt(item, 256, mix?.cover)
    val image = remember(art, style) { art.forWidget(style) }
    val preview = remember(style, image, item, mix?.title, model.state.showPause, largeText) {
        val state = WidgetState(item, model.state.showPause, true, mixTitle = mix?.title, mixAvailable = true)
        app.widgetViews(state, image, if (style.square) 148 else 316, if (style.strip) 68 else 144,
            style, preview = true)
    }
    Column(Modifier.fillMaxSize()) {
        Header("Home screen widgets", model::back)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                WidgetPreview(style, preview)
                Row(Modifier.fillMaxWidth().padding(start = edge, end = edge, top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Line(style.title, Modifier.weight(1f), type.titleLarge)
                    Small(style.grid)
                }
                Text(stringResource(style.description), Modifier.padding(horizontal = edge, vertical = 6.dp),
                    color = colors.onSurfaceVariant, style = type.bodyLarge)
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetStyle.entries.forEach { option ->
                        Pill(option.title, option == style) { style = option }
                    }
                }
                if (style == WidgetStyle.QuickMix) {
                    RowAction("Mix source", R.drawable.ic_lists, mix?.title ?: "Choose a mix") { choosing = true }
                    Hint(if (mix?.tracks?.isEmpty() == true)
                        "No available tracks. Choose another mix or check library access."
                    else "All Quick mix widgets use this selection. Tapping one replaces your current queue.")
                }
                if (style == WidgetStyle.Lyrics) {
                    Hint("Timed lyrics follow playback when the screen is unlocked. Battery Saver keeps a still preview.")
                }
                if (canPin) {
                    Button(onClick = {
                        val extras = Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) }
                        canPin = runCatching { manager.requestPinAppWidget(style.component(app), extras, null) }
                            .getOrDefault(false)
                    }, modifier = Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 12.dp)
                        .heightIn(min = 54.dp)) {
                        Glyph(R.drawable.ic_plus, size = 20.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Add " + style.title, style = type.labelLarge)
                    }
                }
                Hint(pickerHint)
            }
        }
    }
    if (choosing) MixChooser(source, model.mixes, { choosing = false }) {
        model.set(Pref.quickMix, it)
        choosing = false
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, Modifier.padding(horizontal = edge, vertical = 4.dp), style = type.bodyMedium,
        color = colors.onSurfaceVariant)
}

@Composable
private fun WidgetPreview(style: WidgetStyle, views: RemoteViews) {
    val height = if (style.strip) 72.dp else 148.dp
    Box(Modifier.fillMaxWidth().padding(horizontal = edge).height(220.dp).clip(RoundedCornerShape(28.dp))
        .background(Brush.linearGradient(listOf(Color(0xff413336), Color(0xff975345), Color(0xffe99863))))
        .clearAndSetSemantics { contentDescription = style.title + " widget preview" },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * .78f, size.height * 1.25f)
            repeat(16) { index ->
                drawCircle(Paper.copy(alpha = .12f), size.height * (.45f + index * .065f),
                    center, style = Stroke(width = 1.dp.toPx()))
            }
        }
        val width = if (style.square) Modifier.width(height)
            else Modifier.padding(horizontal = 12.dp).widthIn(max = 390.dp).fillMaxWidth()
        // The gallery inflates the same RemoteViews as the launcher, without transport intents.
        key(views, LocalDensity.current.fontScale) {
            AndroidView(factory = { context -> views.apply(context, null) },
                modifier = width.height(height))
        }
    }
}

@Composable
private fun MixChooser(source: String, mixes: List<Mix>, close: () -> Unit, pick: (String) -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text("Quick mix") }, text = {
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            item { MixOption(DAILY, "Daily mix", source, pick) }
            item { MixOption(FAVORITES, "Favorites", source, pick) }
            items(mixes, key = Mix::id) { MixOption(it.id, it.name, source, pick) }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Cancel") } })
}

@Composable
private fun MixOption(id: String, title: String, source: String, pick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { pick(id) }.heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = source == id, onClick = null)
        Line(title, Modifier.padding(start = 14.dp), max = 2)
    }
}
