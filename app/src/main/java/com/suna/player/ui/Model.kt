package com.suna.player.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.playback.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class Page { Home, Library, Search, Playlists, Collection, Player, Video, Sound, Settings, Queue,
    Lyrics, Stats, Storage, About, Licenses, Info, Appearance, Behavior, Data }

data class Route(val page: Page, val title: String = "", val key: String = "")
enum class Panel { Track, Playlist, Add, Timer, Advanced, Speed, Tracks, Sort, Batch, Presets }
enum class FileAction { Folder, Cover, Lyrics, Subtitle, Export, Import, Backup, Restore, Permissions }

data class Request(
    val title: String, val hint: String, val value: String? = null, val button: String = "Save",
    val confirmed: (String) -> Unit,
)

class Model(application: Application) : AndroidViewModel(application) {
    val app = application as Suna
    val catalog = app.catalog
    val dao = catalog.dao
    private val stack = mutableStateListOf(Route(Page.Home))
    val route get() = stack.last()
    val root get() = stack.first().page
    val canBack get() = stack.size > 1 || root != Page.Home
    var options by mutableStateOf(Options())
    var loaded by mutableStateOf(false)
    var access by mutableStateOf(app.access())
    var library by mutableStateOf(Library())
    var scan by mutableStateOf(Scan())
    var engine by mutableStateOf<Engine?>(null)
    var state by mutableStateOf(Transport())
    var mixes by mutableStateOf(emptyList<Mix>())
    var entries by mutableStateOf(emptyMap<String, List<Entry>>())
    var days by mutableStateOf(emptyList<Daily>())
    var bookmarks by mutableStateOf(emptyList<Bookmark>())
    var panel by mutableStateOf<Panel?>(null)
    var request by mutableStateOf<Request?>(null)
    var fileAction by mutableStateOf<FileAction?>(null)
    var pickedItem by mutableStateOf<Item?>(null)
    var pickedMix by mutableStateOf<Mix?>(null)
    var chosen by mutableStateOf(setOf<String>())
    var pendingItems by mutableStateOf(emptyList<Item>())
    var query by mutableStateOf("")
    var category by mutableStateOf("All")
    var searchType by mutableStateOf("All")
    var wideVideo by mutableStateOf(false)
    var pip by mutableStateOf(false)
    var isVisible = false
    val current get() = state.current?.let { library.byId[it.uri] ?: it }

    init {
        viewModelScope.launch {
            app.settings.values.filterNotNull().collect {
                options = it
                if (!loaded && it[Pref.welcomed] && isVisible) catalog.scan()
                loaded = true
            }
        }
        viewModelScope.launch { catalog.library.collect { library = it } }
        viewModelScope.launch { catalog.indexer.status.collect { scan = it } }
        viewModelScope.launch { dao.mixes().collect { mixes = it } }
        viewModelScope.launch {
            dao.entries().map { it.groupBy(Entry::mix) }.flowOn(Dispatchers.Default).collect { entries = it }
        }
        viewModelScope.launch { dao.days().collect { days = it } }
        viewModelScope.launch { dao.bookmarks().collect { bookmarks = it } }
        viewModelScope.launch {
            app.engine.collectLatest { connected ->
                engine = connected
                connected?.visible(isVisible)
                connected?.transport?.collect {
                    val emptied = state.current != null && it.current == null && it.queue.isEmpty()
                    state = it
                    if ((emptied || it.error != null && it.current == null) &&
                        route.page in listOf(Page.Video, Page.Player, Page.Lyrics)) home(Page.Home)
                }
            }
        }
    }

    fun foreground(on: Boolean) {
        isVisible = on
        catalog.setVisible(on)
        engine?.visible(on)
    }

    fun refreshAccess() {
        val latest = app.access()
        val changed = access != latest
        access = latest
        if (loaded && options[Pref.welcomed]) catalog.scan(force = changed, change = latest.partial)
    }

    fun welcome() {
        access = app.access()
        catalog.task {
            app.settings.set(Pref.welcomed, true)
            catalog.scan(true)
        }
    }

    fun <T> set(pref: Setting<T>, value: T) {
        catalog.task { app.settings.set(pref, value) }
    }
    fun toggle(pref: Setting<Set<String>>, value: String) {
        catalog.task { app.settings.toggle(pref, value) }
    }

    fun home(page: Page) {
        panel = null
        chosen = emptySet()
        stack.clear()
        stack.add(Route(page))
    }

    fun go(page: Page, title: String = "", key: String = "") {
        panel = null
        val to = Route(page, title, key)
        if (route != to) stack.add(to)
    }

    fun back() {
        when {
            request != null -> request = null
            panel != null -> panel = null
            chosen.isNotEmpty() -> chosen = emptySet()
            stack.size > 1 -> stack.removeAt(stack.lastIndex)
            else -> home(Page.Home)
        }
    }

    fun play(items: List<Item>, index: Int = 0, listen: Boolean = options[Pref.audioOnly],
        shuffle: Boolean = false, start: Long? = null, expand: Boolean = true) {
        if (index !in items.indices) return
        val link = engine ?: return catalog.report("Connecting to playback. Try again in a moment.")
        link.play(items, index, listen, shuffle, start)
        panel = null
        chosen = emptySet()
        if (expand && route.page !in listOf(Page.Player, Page.Video)) go(Page.Player)
    }

    fun track(item: Item) {
        pickedItem = item
        panel = Panel.Track
    }
    fun select(item: Item) {
        chosen = if (item.uri in chosen) chosen - item.uri else chosen + item.uri
    }
    fun mark(item: Item, edit: (Mark) -> Mark) {
        catalog.task { catalog.update(item.uri, edit) }
    }
    fun favorite(item: Item) = mark(item) { it.copy(favorite = !it.favorite) }
    fun addTo(items: List<Item>) {
        pendingItems = items
        panel = Panel.Add
    }
    fun create(items: List<Item> = emptyList()) {
        panel = null
        request = Request("New playlist", "Playlist name", "", "Create") { name ->
            catalog.task {
                val mix = catalog.create(name, items.map(Item::uri))
                withContext(Dispatchers.Main) {
                    chosen = emptySet()
                    go(Page.Collection, "Playlist", mix.id)
                }
            }
        }
    }
    fun playlistItems(id: String) = entries[id].orEmpty().mapNotNull { library.byId[it.uri] }

    fun rememberSearch() {
        val term = query.trim().take(100)
        if (term.isBlank() || !options[Pref.history]) return
        val old = options[Pref.searches].lines().filter(String::isNotBlank)
        set(Pref.searches, (listOf(term) + old).distinct().take(8).joinToString("\n"))
    }

    fun showMix(mix: Mix) {
        pickedMix = mix
        panel = Panel.Playlist
    }
    fun useDocument(uri: Uri, action: FileAction) {
        catalog.task("Couldn't read the selected document") {
            app.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            when (action) {
                FileAction.Folder -> {
                    app.settings.set(Pref.folders, options[Pref.folders] + uri.toString())
                    app.settings.set(Pref.welcomed, true)
                    catalog.indexer.scan(app.settings.read(), force = true)
                }
                FileAction.Cover -> pickedMix?.let { dao.save(it.copy(cover = uri.toString())) }
                else -> Unit
            }
        }
    }
}

val LocalModel = staticCompositionLocalOf<Model> { error("Suna UI model is missing") }
val ui @Composable get() = LocalModel.current
