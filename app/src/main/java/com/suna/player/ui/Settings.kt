package com.suna.player.ui

import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.suna.player.BuildConfig
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import com.suna.player.design.Dimensions.edge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(page: Page) {
    val model = ui
    val options = model.options
    val title = when (page) {
        Page.Storage -> "Media library"
        Page.Behavior -> "Playback"
        Page.Data -> "Privacy & backup"
        Page.Licenses -> "Licenses"
        else -> page.name
    }
    Column(Modifier.fillMaxSize()) {
        Header(title, model::back)
        if (page == Page.Storage) {
            Storage()
            return@Column
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            when (page) {
                Page.Settings -> {
                    RowAction("Appearance", R.drawable.ic_moon, options[Pref.theme] + " · " + options[Pref.accent]) { model.go(Page.Appearance) }
                    RowAction("Playback", R.drawable.ic_play, "Listening mode, speed and interruptions") { model.go(Page.Behavior) }
                    RowAction("Equalizer", R.drawable.ic_eq, "Presets and sound controls") { model.go(Page.Sound) }
                    RowAction("Media library", R.drawable.ic_folder, "Access, folders and filters") { model.go(Page.Storage) }
                    RowAction("Listening stats", R.drawable.ic_stats) { model.go(Page.Stats) }
                    RowAction("Privacy & backup", R.drawable.ic_lock) { model.go(Page.Data) }
                    RowAction("Notifications", R.drawable.ic_device, "Manage media controls in Android") {
                        model.app.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, model.app.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    RowAction("Home screen widgets", R.drawable.ic_home, "Preview six styles and choose a quick mix") {
                        model.go(Page.Widgets)
                    }
                    Section("Interaction")
                    SettingSwitch("Player gestures", Pref.gestures, "Swipe to change tracks, seek or adjust video")
                    SettingSwitch("Haptic feedback", Pref.haptics)
                    SettingSwitch("Always save battery", Pref.powerSave,
                        if (model.state.systemSaver) "Android Battery Saver is on. Turn this on to keep saving when it ends."
                        else "Slow progress updates and pause levels and crossfade. Automatic with Android Battery Saver.")
                    RowAction("About Suna", R.drawable.ic_info, "Version " + BuildConfig.VERSION_NAME) { model.go(Page.About) }
                }
                Page.Appearance -> {
                    Section("Theme")
                    Choice(listOf("Dark", "AMOLED", "Light", "Adaptive"), options[Pref.theme]) { model.set(Pref.theme, it) }
                    Section("Accent")
                    LazyRow(contentPadding = PaddingValues(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(accents.keys.toList()) { name ->
                            val pair = accents.getValue(name)
                            Column(Modifier.clickable { model.set(Pref.accent, name) }.padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(48.dp).background(if (LocalDark.current) pair.first else pair.second, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    if (name == options[Pref.accent]) Glyph(R.drawable.ic_tick, "Selected", tint = colors.onPrimary)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(name, style = type.bodySmall)
                            }
                        }
                    }
                    SettingSwitch("Artwork colors", Pref.tint, "Pick up colors from the current cover")
                    Section("Accessibility")
                    SettingSwitch("Navigation labels", Pref.labels)
                    SettingSwitch("Screen transitions", Pref.motion, "Turn off for reduced motion")
                    Section("Home sections")
                    homeSections.forEach { label ->
                        SwitchLine(label, label !in options[Pref.homeHidden]) { model.toggle(Pref.homeHidden, label) }
                    }
                }
                Page.Behavior -> {
                    SettingSwitch("Listen to videos by default", Pref.audioOnly)
                    SettingSwitch("Resume playback", Pref.remember, "Save and restore positions. Turning this off keeps the queue and starts recordings at the beginning.")
                    SettingSwitch("Stay paused after interruptions", Pref.pauseOnLoss,
                        "Otherwise Android can resume playback after a temporary loss of audio focus")
                    SettingSwitch("Smart shuffle", Pref.smart, "Spread artists across new shuffled queues")
                    SettingSwitch("Infinite autoplay", Pref.autoplay,
                        "Keep playing when the queue ends. Device songs stay local. Online songs use data to find and play related music on the same service.")
                    SettingSwitch("Subtitles", Pref.subtitles)
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        SettingSwitch("Automatic picture-in-picture", Pref.autoPip, "Keep fullscreen video visible when leaving Suna")
                    }
                    RowAction("Speed and pitch", R.drawable.ic_wave, speedLabel(options[Pref.speed])) { model.panel = Panel.Speed }
                    Section("Skip interval")
                    Choice(listOf("5", "10", "15", "30", "60"), options[Pref.skip].toString(), " s") { model.set(Pref.skip, it.toInt()) }
                    Section("Fade in and out")
                    Choice(listOf("0", "1", "2", "4", "6"), options[Pref.fade].toString(), " s") { model.set(Pref.fade, it.toInt()) }
                    Section("Crossfade songs")
                    Choice(listOf("0", "1", "2", "3", "4"), options[Pref.crossfade].toString(), " s") {
                        model.set(Pref.crossfade, it.toInt())
                    }
                    Small("Choose one fade style. Crossfade overlaps compatible songs at normal speed and pitch. " +
                        "It pauses for video, short clips, timers, loops and battery saver.",
                        Modifier.padding(horizontal = edge, vertical = 8.dp), max = 10)
                    Text("Headphone disconnection pauses playback. Android controls calls, alarms and audio focus.",
                        Modifier.padding(edge), style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
                Page.Data -> {
                    Text("Device searches, files and listening history stay on this device. Exported files can contain filenames, folders and listening history. Choose a local destination to keep them private.",
                        Modifier.padding(edge), style = type.bodyLarge)
                    SettingSwitch("Online music", Pref.online,
                        "Search YouTube Music or Audius. Your chosen service receives online requests. Lyric lookup shares the online title and artist with LRCLIB when you ask. Switch off to stop streams and downloads, clear online caches and keep your playlists and saved files.")
                    ProviderLinks(Modifier.padding(horizontal = edge))
                    SettingSwitch("Remember history", Pref.history, "Record plays, listening time and recent device searches")
                    if (model.options[Pref.history]) SettingSwitch("Remember songs by day", Pref.dailyReplay,
                        "Keep up to 90 days of listening time per recording on this device for Play this day. Clear history removes these details.")
                    RowAction("Clear history", R.drawable.ic_remove, destructive = true) {
                        model.request = Request("Clear listening history?", "This removes play counts, daily song details, listening time and recent searches. Your queue and saved positions stay.",
                            button = "Clear") {
                            model.engine?.resetHistoryClock()
                            model.catalog.task {
                                model.catalog.clearHistory()
                                model.app.settings.set(Pref.searches, "")
                            }
                        }
                    }
                    Section("Local backup")
                    Text("Back up playlists, favorites, library edits, imported lyrics, bookmarks, resume points, play counts and daily listening time. Only accessible local recordings are included. Streams, covers, settings, search terms and media files stay separate. Maximum 16 MB.",
                        Modifier.padding(horizontal = edge, vertical = 8.dp), style = type.bodyMedium, color = colors.onSurfaceVariant)
                    RowAction("Save backup", R.drawable.ic_share) { model.choose(FileAction.Backup) }
                    RowAction("Restore backup", R.drawable.ic_download) { model.choose(FileAction.Restore) }
                }
                Page.About -> {
                    val context = LocalContext.current
                    Column(Modifier.padding(edge)) {
                        Wordmark(154.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("सुन   ·   Just listen.", style = type.titleLarge)
                        Spacer(Modifier.height(16.dp))
                        Text("Suna Player " + BuildConfig.VERSION_NAME, style = type.titleMedium)
                        Small("com.suna.player")
                        Spacer(Modifier.height(16.dp))
                        Text("Play music and videos offline. For YouTube Music and Audius, open " +
                            if (model.options[Pref.online]) "the Online tab." else "Search → Online.",
                            style = type.bodyLarge)
                        Spacer(Modifier.height(12.dp))
                        Text("Suna has no ads, accounts or analytics. Supported formats depend on your device.",
                            style = type.bodyLarge)
                    }
                    RowAction("Latest release on GitHub", R.drawable.ic_external, "View release notes and download the APK") {
                        model.openLatestRelease(context)
                    }
                    RowAction("Open-source licenses", R.drawable.ic_info) { model.go(Page.Licenses) }
                }
                Page.Licenses -> Licenses()
                else -> Unit
            }
        }
    }
}

@Composable
private fun Licenses() {
    val model = ui
    val notices = listOf("AndroidX, Media3, Kotlin, Coroutines, Guava and Okio" to R.raw.apache_license,
        "Protocol Buffers for DataStore" to R.raw.protobuf_license,
        "Plus Jakarta Sans" to R.raw.plus_jakarta_license)
    for ((name, resource) in notices) {
        var expanded by remember { mutableStateOf(false) }
        RowAction(name, R.drawable.ic_info, if (expanded) "Collapse license" else "Read license") { expanded = !expanded }
        if (expanded) {
            val text by produceState("", resource) {
                value = withContext(Dispatchers.IO) {
                    model.app.resources.openRawResource(resource).bufferedReader().use { it.readText() }
                }
            }
            Text(text, Modifier.padding(edge), style = type.bodySmall)
        }
    }
}

@Composable
private fun Choice(values: List<String>, selected: String, suffix: String = "", change: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(values) { value -> Pill(value + suffix, value == selected) { change(value) } }
    }
}

@Composable
private fun SettingSwitch(label: String, key: Setting<Boolean>, hint: String? = null) {
    val model = ui
    SwitchLine(label, model.options[key], hint) { model.set(key, it) }
}

@Composable
private fun Storage() {
    val model = ui
    val options = model.options
    val access = model.access
    val folders = options[Pref.folders]
    val duplicates = model.library.duplicateCandidates
    val hidden = model.library.hidden
    val all = remember(model.library, options[Pref.excluded]) {
        (model.library.items.map { it.media.folder }.toSet() + options[Pref.excluded]).filter(String::isNotBlank).sorted()
    }
    var expanded by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(false) }
    val grants = listOfNotNull("Audio".takeIf { access.audio }, "Video".takeIf { access.video },
        "Selected videos".takeIf { access.partial }).joinToString(" · ").ifBlank { "No automatic access" }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            RowAction("Media access", R.drawable.ic_device, grants) { model.choose(FileAction.Permissions) }
            RowAction("Choose a folder", R.drawable.ic_folder, "Grant read access to a local folder") { model.choose(FileAction.Folder) }
            RowAction(if (model.scan.busy) "Refreshing…" else "Refresh library", R.drawable.ic_refresh,
                model.scan.problem ?: quantity(R.plurals.items, model.library.items.size)) { model.catalog.scan(true) }
        }
        if (folders.isNotEmpty()) {
            item { Section("Selected folders") }
            items(folders.toList()) { uri ->
                val hint = if (uri in model.scan.offlineTrees) "Drive disconnected. Reconnect it to see these files." else null
                RowAction(uri.toUri().lastPathSegment ?: "Folder", R.drawable.ic_folder, hint, trailing = {
                    Action(R.drawable.ic_close, "Remove folder") {
                        model.request = Request("Stop reading this folder?", "Files will remain on your device.",
                            button = "Remove") {
                            model.catalog.task {
                                val parsed = uri.toUri()
                                val resolver = model.app.contentResolver
                                if (resolver.persistedUriPermissions.any { it.uri == parsed && it.isReadPermission })
                                    resolver.releasePersistableUriPermission(parsed, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                model.app.settings.set(Pref.folders, folders - uri)
                                model.catalog.indexer.scan(model.app.settings.read(), force = true)
                            }
                        }
                    }
                })
            }
        }
        item {
            Section("Minimum duration")
            Choice(listOf("0", "5", "15", "30", "60"), options[Pref.minDuration].toString(), " s") {
                model.set(Pref.minDuration, it.toInt())
            }
            SettingSwitch("Watch for changes", Pref.observe, "Update the index while Suna is open")
            SettingSwitch("Include hidden files", Pref.hidden, "Only files Android makes available")
            SettingSwitch("Merge overlapping folders", Pref.duplicates,
                "Hide a second copy when a selected folder overlaps Android media")
            RowAction("Folder exclusions", R.drawable.ic_folder,
                options[Pref.excluded].size.toString() + " excluded") { expanded = !expanded }
        }
        if (expanded) {
            if (all.isEmpty()) item { Small("No indexed folders", Modifier.padding(edge)) }
            items(all) { folder ->
                SwitchLine(folder, folder !in options[Pref.excluded], "Include in library") { model.toggle(Pref.excluded, folder) }
            }
        }
        item {
            RowAction("Duplicates and hidden files", R.drawable.ic_library,
                quantity(R.plurals.matches, duplicates.size) + " · " + hidden.size + " hidden") { manage = !manage }
        }
        if (manage) {
            item { Small("Matches use filename and size. Hiding a file only changes Suna.", Modifier.padding(edge), 4) }
            items((hidden + duplicates).distinctBy(Item::uri)) { item ->
                SwitchLine(item.media.file, !item.mark.hidden, item.media.folder + " · Include in library") { enabled ->
                    model.mark(item) { it.copy(hidden = !enabled) }
                }
            }
        }
    }
}
