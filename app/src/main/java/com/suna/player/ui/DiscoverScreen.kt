package com.suna.player.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.online.*
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun DiscoverCard(open: () -> Unit) {
    val languages = SongLanguage.choices(ui.options[Pref.languages])
    HorizonCard(Modifier.clickable(role = Role.Button, onClick = open)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Discover", style = type.titleMedium)
            Spacer(Modifier.width(6.dp))
            Glyph(R.drawable.ic_right, size = 18.dp)
        }
        Text(languages.joinToString(" · ") { it.name }, style = type.bodyMedium)
    }
}

/** A sunrise drawn with the listener's accent, sized to the card and independent of remote artwork. */
@Composable
private fun HorizonCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val accent = colors.primary
    val base = colors.surfaceContainer
    val wideText = largeText
    Box(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 8.dp)
        .clip(RoundedCornerShape(24.dp)).background(base).then(modifier)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val sun = Offset(w * .81f, h * .38f)
            drawRect(Brush.radialGradient(listOf(accent.copy(.34f), Color.Transparent), sun, w * .55f))
            drawCircle(accent, minOf(h * .22f, w * .115f), sun)
            repeat(4) { layer ->
                val y = h * (.40f + layer * .125f)
                val offset = layer * w * -.07f
                val ridge = Path().apply {
                    moveTo(w * .25f, h)
                    cubicTo(w * .43f, y, w * .58f + offset, y + h * .24f, w * .67f + offset, y + h * .07f)
                    cubicTo(w * .75f + offset, y - h * .1f, w * .81f + offset, y + h * .34f, w * .94f + offset, y)
                    lineTo(w, y - h * .08f)
                    lineTo(w, h)
                    close()
                }
                drawPath(ridge, lerp(accent, base, .27f + layer * .2f))
            }
            drawRect(Brush.horizontalGradient(listOf(base, Color.Transparent),
                startX = w * .37f, endX = w * .82f))
            if (wideText) drawRect(base.copy(.78f))
        }
        Column(Modifier.fillMaxWidth(if (wideText) 1f else .78f).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
internal fun DiscoverScreen(feed: DiscoverFeed = ui.discover) {
    val model = ui
    val filter = feed.filter
    val pages = feed.pages
    val languages = feed.languages
    var editing by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(feed) { onDispose { feed.stop() } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Header("Discover", model::back) {
            if (model.options[Pref.online] && languages.isNotEmpty()) {
                TextButton({ editing = true }) {
                    Glyph(R.drawable.ic_globe, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Languages")
                }
                Action(R.drawable.ic_refresh, "Refresh recommendations", enabled = feed.pending.isEmpty()) {
                    feed.refresh()
                }
            }
        }
        if (!model.options[Pref.online] || languages.isEmpty()) {
            Empty("Discover online music", "Choose songs in your favorite languages.", "Online music") {
                model.back()
            }
            return@Column
        }
        val history = model.options[Pref.history]
        val streams = model.library.streams
        val day = LocalDate.now()
        val mood = feed.mood
        val revision = feed.revision
        var limit by remember(filter, revision) { mutableIntStateOf(RESULT_LIMIT) }
        val picks by key(revision, filter, day, history) {
            produceState<List<Pick>?>(null, pages, streams, limit) {
                val selected = languages.filter { filter == null || it == filter }.associateWith { pages[it].orEmpty() }
                val previous = if (feed.expanded || limit > RESULT_LIMIT) value.orEmpty() else emptyList()
                value = withContext(Dispatchers.Default) {
                    languageMix(selected, streams, history, day, limit + 1, previous)
                }
            }
        }
        val songs = remember(picks, limit) { picks.orEmpty().take(limit) }
        val tracks = remember(songs) { songs.map { it.result.item } }
        val title = listOfNotNull(mood?.name, filter?.name ?: languages.joinToString(" + ") { it.name })
            .joinToString(" · ") + " mix"
        val busy = feed.pending.isNotEmpty() || picks == null
        val state = key(filter, revision) { rememberLazyListState() }
        val buffered = picks.orEmpty().size > limit
        val more = buffered || feed.hasNext
        fun advance() {
            if (buffered) limit += RESULT_LIMIT else feed.more()
        }
        // Fetch only as the listener approaches the end, never from a composed offscreen footer.
        val nearEnd by remember(state) {
            derivedStateOf {
                val layout = state.layoutInfo
                state.firstVisibleItemIndex > 0 && (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >=
                    layout.totalItemsCount - 4
            }
        }
        LaunchedEffect(nearEnd, songs.size, more, buffered, busy) {
            if (nearEnd && more && !busy && feed.failed.isEmpty()) advance()
        }
        LazyColumn(Modifier.widthIn(max = 800.dp).fillMaxSize(), state, contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                ScrollPills {
                    Pill("All moods", mood == null, compact = true) {
                        if (mood != null) feed.open(languages.mapTo(mutableSetOf()) { it.code })
                    }
                    Mood.entries.forEach { style ->
                        Pill(style.name, mood == style, compact = true) {
                            if (style != mood) feed.open(languages.mapTo(mutableSetOf()) { it.code }, style)
                        }
                    }
                }
                ScrollPills {
                    if (languages.size > 1) Pill("For you", filter == null, compact = true) { feed.select(null) }
                    languages.forEach { language ->
                        Pill(language.name, language == filter || languages.size == 1, compact = true) { feed.select(language) }
                    }
                }
                if (busy && songs.isEmpty()) LoadingSongs("Finding songs…")
                if (feed.failed.isNotEmpty() && !busy) {
                    val names = feed.failed.joinToString(", ") { it.name }
                    RowAction("Try again", R.drawable.ic_refresh, "Couldn’t refresh $names") { feed.refresh(retry = true) }
                }
            }
            if (songs.isNotEmpty()) {
                item {
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically) {
                        Button({ model.play(tracks) }, Modifier.heightIn(min = 48.dp)) {
                            Glyph(R.drawable.ic_play, size = 18.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Play all")
                        }
                        Row {
                            Action(R.drawable.ic_shuffle, "Shuffle this mix") { model.play(tracks, shuffle = true) }
                            Action(R.drawable.ic_queue, "Add mix to queue") { model.engine?.enqueue(tracks) }
                            Action(R.drawable.ic_plus, "Save mix as playlist") { model.create(tracks, title) }
                            BatchDownload(remember(songs) { songs.map(Pick::result) }, Provider.YouTube, compact = true)
                        }
                    }
                }
                itemsIndexed(songs, key = { _, pick -> pick.result.item.uri }) { index, pick ->
                    val hint = pick.why.ifEmpty { if (filter == null) pick.language.name else "" }
                    val caption = listOf(tracks[index].artist, hint).filter(String::isNotBlank).joinToString(" · ")
                    OnlineSong(pick.result, tracks[index], Provider.YouTube, model.download, caption) {
                        model.play(tracks, index)
                    }
                }
                if (busy) item { LoadingSongs("Finding more songs…", 1) }
                else if (more) item {
                    TextButton({ advance() }, Modifier.fillMaxWidth()) { Text("Load more songs") }
                }
                item {
                    Text("Suna sorts these suggestions on your phone using favorites" +
                        (if (history) " and listening history" else "") + ". Language matches can vary.",
                        Modifier.padding(edge), style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
            } else if (!busy && feed.failed.isEmpty()) item {
                Empty("No songs found", "Try another language or refresh your recommendations.",
                    "Choose languages") { editing = true }
            }
        }
    }
    if (editing && model.options[Pref.online] && languages.isNotEmpty()) {
        LanguagePicker(languages, close = { editing = false }) { choices ->
            editing = false
            model.set(Pref.languages, choices)
            feed.open(choices, feed.mood)
        }
    }
}

@Composable
private fun LanguagePicker(initial: List<SongLanguage>, close: () -> Unit, apply: (Set<String>) -> Unit) {
    var choices by rememberSaveable { mutableStateOf(initial.map { it.code }) }
    AlertDialog(onDismissRequest = close, title = { Text("Song languages") },
        text = {
            Column {
                Text("Choose up to $MAX_LANGUAGES for your mix.", style = type.bodyMedium)
                LazyColumn(Modifier.heightIn(max = 380.dp).padding(top = 8.dp)) {
                    items(SongLanguage.entries, key = { it.code }) { language ->
                        val checked = language.code in choices
                        val enabled = checked || choices.size < MAX_LANGUAGES
                        Row(Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Checkbox) {
                            choices = if (it) choices + language.code else choices - language.code
                        }.heightIn(min = 52.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val tint = if (enabled) colors.onSurface else colors.onSurfaceVariant
                                Text(language.name, style = type.titleMedium, color = tint)
                                if (language.nativeName != language.name) Small(language.nativeName)
                            }
                            Checkbox(checked, null, enabled = enabled)
                        }
                    }
                }
            }
        },
        confirmButton = { Button({ apply(choices.toSet()) }, enabled = choices.isNotEmpty()) { Text("Apply") } },
        dismissButton = { TextButton(close) { Text("Cancel") } })
}
