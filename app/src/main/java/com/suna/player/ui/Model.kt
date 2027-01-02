package com.suna.player.ui

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suna.player.Suna
import com.suna.player.data.*
import com.suna.player.playback.*
import com.suna.player.online.lookupLyrics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class Page { Home, Library, Search, Playlists, Collection, Player, Video, Sound, Settings, Queue,
    Lyrics, Stats, Storage, About, Licenses, Info, Appearance, Behavior, Data, AddMedia, OrderPlaylist, Widgets, Online, Discover, Daily, Transfers, Radio, ImportReview, Versions }

data class Route(val page: Page, val title: String = "", val key: String = "") {
    // Keep potentially large selections in the ViewModel, out of the saved state Bundle.
    internal val additions by lazy { PlaylistDraft() }
}
enum class Panel { Track, Playlist, Add, Timer, Advanced, Speed, Tracks, Sort, Batch, Presets }
enum class FileAction { Folder, Cover, Lyrics, Subtitle, Export, Import, Backup, Restore, Permissions, Original }

data class Request(
    val title: String, val hint: String, val value: String? = null, val button: String = "Save",
    val confirmed: (String) -> Unit,
)

class Model(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    internal var importing by mutableStateOf<PlaylistImport?>(null)
    internal val picker = DocumentPicker(savedState)
    val app = application as Suna
    internal val online = OnlineSearch(app.music, app.catalog, viewModelScope)
    internal val discover = DiscoverFeed(viewModelScope, { app.onlineEnabled },
        { app.catalog.rememberDetails(it) }, app.music::discover)
    internal val download = OnlineDownload(this, viewModelScope)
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
    val showMeter get() = options[Pref.visualizer] && !state.savingPower(options)
    var mixes by mutableStateOf(emptyList<Mix>())
    var entries by mutableStateOf(emptyMap<String, List<Entry>>())
    var days by mutableStateOf(emptyList<Daily>())
    var bookmarks by mutableStateOf(emptyList<Bookmark>())
    var panel by mutableStateOf<Panel?>(null)
    var request by mutableStateOf<Request?>(null)
    fun choose(action: FileAction) = picker.request(action, current?.uri, pickedMix)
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
    private var lyricsJob: Job? = null
    internal var lookingUp by mutableStateOf<String?>(null)
        private set

    internal fun lookup(item: Item) {
        if (!app.onlineEnabled || !item.online || item.needsDetails || lookingUp != null) return
        val uri = item.uri
        lookingUp = uri
        lyricsJob = viewModelScope.launch {
            try {
                val result = withTimeoutOrNull(16_000) { app.audius.http.lookupLyrics(item.media) }
                ensureActive()
                if (!app.onlineEnabled || current?.uri != uri) return@launch
                if (result == null) catalog.report("No close lyric match found. You can choose a local LRC file.")
                else catalog.setOnlineLyrics(result)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (isActive) catalog.report("Couldn’t reach LRCLIB. Check your connection and try again.")
            } finally {
                if (isActive) lookingUp = null
            }
        }
    }

    private fun cancelLyrics() {
        lyricsJob?.cancel()
        lookingUp = null
    }

    val current get() = state.current?.let { library.byId[it.uri] ?: it }

    init {
        viewModelScope.launch {
            app.settings.values.filterNotNull().collect {
                if (!it[Pref.online]) {
                    online.disable()
                    discover.clear()
                    download.cancel()
                    cancelLyrics()
                    if (options[Pref.online]) {
                        com.suna.player.design.Artwork.trim(hidden = true)
                        if (pickedItem?.online == true) {
                            pickedItem = null
                            panel = null
                        }
                        pendingItems = pendingItems.filterNot(Item::online)
                    }
                }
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
                    if (state.current?.uri != it.current?.uri) cancelLyrics()
                    state = it
                    if ((emptied || it.error != null && it.current == null) &&
                        route.page in listOf(Page.Video, Page.Player, Page.Lyrics)) home(Page.Home)
                }
            }
        }
    }

    fun openWidgetLyrics() {
        viewModelScope.launch {
            val connected = app.engine.filterNotNull().first()
            connected.awaitRestored()
            if (connected.transport.value.current != null) go(Page.Lyrics) else home(Page.Library)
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
        importing = null
        panel = null
        chosen = emptySet()
        stack.clear()
        stack.add(Route(page))
    }

    fun go(page: Page, title: String = "", key: String = "") {
        panel = null
        val to = Route(page, title, key)
        // Returning through the mini player closes tools opened over the same player.
        val player = if (page == Page.Player) stack.indexOfLast { it.page == Page.Player } else -1
        if (player >= 0) {
            while (stack.lastIndex > player) stack.removeAt(stack.lastIndex)
        } else if (route != to) stack.add(to)
    }

    fun back() {
        when {
            request != null -> request = null
            panel != null -> panel = null
            chosen.isNotEmpty() -> chosen = emptySet()
            route.page == Page.Online && online.back() -> Unit
            stack.size > 1 -> {
                if (route.page == Page.ImportReview) importing = null
                stack.removeAt(stack.lastIndex)
            }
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
        catalog.task {
            if (item.online) catalog.rememberStreams(listOf(item))
            catalog.update(item.uri, edit)
        }
    }
    fun favorite(item: Item) = mark(item) { it.copy(favorite = !it.favorite) }
    fun addTo(items: List<Item>) {
        pendingItems = items
        panel = Panel.Add
    }
    fun create(items: List<Item> = emptyList(), suggested: String = "") {
        panel = null
        request = Request("New playlist", "Playlist name", suggested.take(120), "Create") { name ->
            catalog.task {
                catalog.rememberStreams(items)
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
        catalog.task { app.settings.rememberSearch(term) }
    }

    fun showMix(mix: Mix) {
        pickedMix = mix
        panel = Panel.Playlist
    }

}

val LocalModel = staticCompositionLocalOf<Model> { error("Suna UI model is missing") }
val ui @Composable get() = LocalModel.current
