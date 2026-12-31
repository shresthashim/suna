package com.suna.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import com.suna.player.domain.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ImportReview() {
    val model = ui
    val plan = model.importing ?: return
    val library = model.library
    var title by remember(plan) { mutableStateOf(plan.name) }
    var choices by remember(plan) { mutableStateOf(emptyMap<Int, String>()) }
    var choosing by remember(plan) { mutableStateOf<Int?>(null) }
    var saving by remember(plan) { mutableStateOf(false) }
    var issues by remember(plan) { mutableStateOf(false) }
    val summary by produceState<ImportSummary?>(null, plan, choices, library.byId) {
        val current = choices
        value = withContext(Dispatchers.Default) { plan.resolve(current, library.byId) }
    }
    val review = summary
    val count = review?.ready?.size ?: 0
    val list = rememberLazyListState()
    LaunchedEffect(issues) { list.scrollToItem(0) }

    fun save() {
        if (saving || title.isBlank() || count == 0) return
        val selection = choices
        val name = title.trim()
        saving = true
        model.catalog.task("Couldn’t import the playlist") {
            try {
                val items = plan.resolve(selection, model.catalog.snapshot().byId).ready
                if (items.map(Item::uri) != review?.ready?.map(Item::uri)) {
                    model.catalog.report("The library changed. Review the available recordings again.")
                    return@task
                }
                val mix = model.catalog.create(name, items.map(Item::uri))
                withContext(Dispatchers.Main) {
                    if (model.importing === plan && model.route.page == Page.ImportReview) {
                        model.back()
                        model.go(Page.Collection, "Playlist", mix.id)
                    }
                    model.catalog.report("Imported " + quantityForImport(model, items.size))
                }
            } finally {
                withContext(Dispatchers.Main) { saving = false }
            }
        }
    }

    BackHandler(saving) {}
    Column(Modifier.fillMaxSize()) {
        Header("Review import", { if (!saving) model.back() }) {
            Button(::save, enabled = !saving && count > 0 && title.isNotBlank()) { Text("Save $count") }
        }
        if (review == null || saving) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (review == null) return@Column
        LazyColumn(Modifier.weight(1f), list, contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                OutlinedTextField(title, { title = it.take(120) }, singleLine = true, enabled = !saving,
                    label = { Text("Playlist name") }, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 8.dp))
                val summaryText = ImportStatus.entries.mapNotNull { status ->
                    review.counts[status]?.let { number ->
                        "$number " + when (status) {
                            ImportStatus.Ambiguous -> "ambiguous"
                            ImportStatus.External -> "external"
                            else -> status.label().lowercase()
                        }
                    }
                }.joinToString(" · ")
                Text(summaryText, Modifier.padding(horizontal = edge, vertical = 8.dp), style = type.titleMedium)
                if (count != plan.lines.size) {
                    Text("Only ready recordings will be saved in file order. Tap a matched row to choose a version or skip it.",
                        Modifier.padding(horizontal = edge, vertical = 4.dp), color = colors.onSurfaceVariant, style = type.bodyMedium)
                    ScrollPills {
                        Pill("All entries", !issues) { issues = false }
                        Pill("Needs review", issues) { issues = true }
                    }
                } else if (issues) TextButton({ issues = false }) { Text("All entries are ready") }
            }
            val rows = review.results.withIndex().filter { !issues || it.value.status != ImportStatus.Ready }
            items(rows, key = { it.index }) { (index, row) ->
                val caption = if (row.status == ImportStatus.Ready) row.item?.let { it.artist + " · " + it.title } else null
                val selectable = !saving && row.line.options.isNotEmpty()
                RowAction((index + 1).toString() + ". " + row.line.label, when (row.status) {
                    ImportStatus.Ready -> R.drawable.ic_tick
                    ImportStatus.Skipped -> R.drawable.ic_minus
                    else -> R.drawable.ic_info
                }, caption ?: row.status.label(),
                    click = if (!selectable) null else ({ choosing = index }))
            }
        }
    }
    choosing?.let { index ->
        val row = plan.lines[index]
        AlertDialog(onDismissRequest = { choosing = null }, title = { Text(row.label, maxLines = 2) },
            text = {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    items(row.options, key = Item::uri) { option ->
                        val item = library.byId[option.uri]
                        val storage = volume(option.media.source)?.let { if (it == "primary") "Device" else it }
                        val detail = listOfNotNull(storage, option.media.folder.trim('/').ifBlank { null },
                            option.media.file, formatTime(option.duration)).joinToString(" · ")
                        RowAction(option.title, if (option.video) R.drawable.ic_video else R.drawable.ic_music,
                            if (item == null) "No longer available" else detail,
                            click = if (item == null) null else ({
                                choices = choices + (index to item.uri)
                                choosing = null
                            }))
                    }
                }
            }, dismissButton = { TextButton({ choosing = null }) { Text("Cancel") } },
            confirmButton = { TextButton({ choices = choices + (index to ""); choosing = null }) { Text("Skip entry") } })
    }
}

private fun quantityForImport(model: Model, count: Int) =
    model.app.resources.getQuantityString(R.plurals.imported, count, count)

private fun ImportStatus.label() = when (this) {
    ImportStatus.Ready -> "Ready"
    ImportStatus.Missing -> "Missing"
    ImportStatus.Ambiguous -> "Multiple matches"
    ImportStatus.Duplicate -> "Duplicate"
    ImportStatus.External -> "External link ignored"
    ImportStatus.Skipped -> "Skipped"
}
