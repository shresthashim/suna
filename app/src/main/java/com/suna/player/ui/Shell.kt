package com.suna.player.ui

import androidx.compose.ui.res.stringResource
import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.suna.player.MainActivity
import com.suna.player.R
import com.suna.player.data.*
import com.suna.player.design.*
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SunaScreen(model: Model) {
    // Report time to the welcome screen or the first usable local library snapshot.
    ReportDrawnWhen { model.loaded && (!model.options[Pref.welcomed] || model.library.ready) }
    CompositionLocalProvider(LocalModel provides model) {
        SunaTheme(model.options) {
            val view = LocalView.current
            val activity = LocalActivity.current as MainActivity
            val lightBars = !LocalDark.current && model.loaded && model.options[Pref.welcomed] &&
                model.route.page != Page.Video
            SideEffect {
                WindowCompat.getInsetsController(activity.window, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
            val snackbar = remember { SnackbarHostState() }
            LaunchedEffect(model) {
                model.catalog.messages.collectLatest {
                    // Now playing already shows the error above the seek bar, with recovery actions.
                    if (model.route.page == Page.Player && model.panel == null &&
                        it == model.engine?.transport?.value?.error) return@collectLatest
                    snackbar.showSnackbar(it, duration = SnackbarDuration.Short)
                }
            }
            FileRequests()
            BackHandler(enabled = model.canBack || model.chosen.isNotEmpty()) { model.back() }
            Surface(Modifier.fillMaxSize(), color = colors.background, contentColor = colors.onBackground) {
                Box(Modifier.fillMaxSize()) {
                    when {
                        !model.loaded -> Box(Modifier.fillMaxSize().background(Ink))
                        !model.options[Pref.welcomed] -> Welcome()
                        else -> MainContent(snackbar)
                    }
                    if (model.panel != null) Panels()
                    model.request?.let { Prompt(it) }
                    DownloadProgress(model.download)
                    if (!model.loaded || !model.options[Pref.welcomed]) {
                        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                    }
                }
            }
        }
    }
}

@Composable
private fun Welcome() {
    val model = ui
    val granted = model.access.any
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val wide = maxWidth > maxHeight && maxWidth > 580.dp
        val artHeight = when {
            wide -> maxHeight
            largeText || maxHeight < 680.dp -> minOf(maxHeight * .29f, maxWidth * .7f)
            else -> minOf(maxHeight * .62f, maxWidth * 1.16f)
        }
        val artWidth = if (wide) maxWidth / 2 else maxWidth
        val copyWidth = if (wide) maxWidth / 2 else minOf(520.dp, maxWidth)
        val height = maxHeight
        val scroll = rememberScrollState()
        Box(Modifier.fillMaxWidth().then(if (wide) Modifier else Modifier.verticalScroll(scroll)).heightIn(min = height)) {
            Box(Modifier.size(artWidth, artHeight)) {
                Image(painterResource(R.drawable.horizon), null, Modifier.fillMaxSize(),
                    alignment = Alignment.Center, contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(if (wide) Brush.horizontalGradient(
                    0f to Color.Transparent, .78f to Color.Transparent, 1f to Ink) else Brush.verticalGradient(
                    0f to Color.Transparent, .64f to Color.Transparent, 1f to Ink)))
            }
            Column(Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter)
                .width(copyWidth)
                .then(if (wide) Modifier.heightIn(max = height).verticalScroll(scroll) else Modifier.padding(top = artHeight * .76f))
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 28.dp)
                .padding(top = 20.dp, bottom = 16.dp), horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Image(painterResource(R.drawable.wordmark), stringResource(R.string.wordmark), Modifier.width(142.dp).aspectRatio(171f/42))
                    Text(stringResource(R.string.nepali), Modifier.widthIn(min = 64.dp), color = Ember, style = type.headlineSmall, softWrap = false)
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.tagline), style = type.displaySmall, color = Paper)
                Spacer(Modifier.height(8.dp))
                Text(welcomeHint(model.access),
                    style = type.bodyLarge, color = Color(0xffccc7bf))
                Spacer(Modifier.height(24.dp))
                Button(onClick = {
                    if (granted) {
                        model.home(Page.Library)
                        model.welcome()
                    } else model.choose(FileAction.Permissions)
                },
                    Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = Ink)) {
                    Text(if (granted) "Open library" else "Allow media access",
                        style = type.labelLarge, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { model.choose(FileAction.Folder) },
                    Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    border = BorderStroke(1.dp, Color(0xff57514b)), colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper)) {
                    Glyph(R.drawable.ic_folder, size = 20.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Choose a folder", style = type.labelLarge, textAlign = TextAlign.Center)
                }
                TextButton(onClick = { model.welcome() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (granted) "Go to Home" else "Skip for now",
                        style = type.titleSmall, color = Color(0xffc3beb6))
                }
            }
        }
    }
}

private val primaryPages = linkedMapOf(
    Page.Home to R.drawable.ic_home, Page.Search to R.drawable.ic_search,
    Page.Library to R.drawable.ic_library, Page.Playlists to R.drawable.ic_lists,
)

@Composable
private fun MainContent(snackbar: SnackbarHostState) {
    val model = ui
    val route = model.route
    val full = route.page in listOf(Page.Player, Page.Video)
    val holder = rememberSaveableStateHolder()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 700.dp
        val twoColumns = maxWidth >= (if (largeText) 1100.dp else 880.dp)
        val player = route.page == Page.Player
        val nav = route.page in primaryPages.keys + Page.Collection ||
            (route.page == Page.Online && model.options[Pref.online])
        val typing = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        val showMini = !full && route.page != Page.Lyrics && model.current != null && model.chosen.isEmpty() &&
            !(typing && route.page in listOf(Page.AddMedia, Page.Search, Page.Online))
        Row(Modifier.fillMaxSize().then(if (full) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))) {
            if (rail && nav) Navigation(true)
            Column(Modifier.weight(1f)) {
                Box(Modifier.weight(1f)) {
                    val duration = if (LocalMotion.current && !model.pip && !model.state.savingPower(model.options)) 260 else 0
                    AnimatedContent(route, transitionSpec = {
                        val expanding = targetState.page == Page.Player
                        val shrinking = initialState.page == Page.Player
                        val enter = if (expanding) slideInVertically(tween(duration)) { it * 3 / 4 } else EnterTransition.None
                        val exit = if (shrinking) slideOutVertically(tween(duration)) { it * 3 / 4 } else ExitTransition.None
                        // SurfaceView is composited separately. Avoid applying destination alpha to it.
                        if (targetState.page == Page.Video || initialState.page == Page.Video)
                            EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(duration)) + enter) togetherWith (fadeOut(tween(duration/2)) + exit)
                    }, label = "destination") { target ->
                        val key = target.page.name + "/" + target.title + "/" + target.key
                        holder.SaveableStateProvider(key) {
                            when (target.page) {
                                Page.Home -> Home(twoColumns)
                                Page.Library, Page.Collection, Page.Search, Page.Playlists -> Browser(target, twoColumns)
                                Page.Player -> NowPlaying()
                                Page.Video -> VideoPlayer()
                                Page.Queue -> QueueScreen()
                                Page.AddMedia -> AddMedia(target)
                                Page.OrderPlaylist -> OrderPlaylist(target.key)
                                Page.Lyrics -> LyricsScreen()
                                Page.Widgets -> WidgetsScreen(target.title)
                                Page.Online -> OnlineScreen()
                                Page.Discover -> DiscoverScreen()
                                Page.Transfers -> TransferScreen()
                                Page.Daily -> MadeForYou(target.key)
                                Page.Radio -> LocalRadio(target.key)
                                Page.ImportReview -> ImportReview()
                                Page.Versions -> Versions(target.key)
                                Page.Sound -> SoundScreen()
                                Page.Stats -> Statistics()
                                Page.Info -> InfoScreen(target.key)
                                else -> SettingsScreen(target.page)
                            }
                        }
                    }
                    // Share the page's measured space. The mini player and tabs remain reachable
                    // during a confirmation, including on narrow screens and with larger text.
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter)
                        .then(if (full) Modifier.navigationBarsPadding() else Modifier)
                        .padding(bottom = 8.dp))
                    if (model.scan.busy && nav && !player) {
                        LinearProgressIndicator(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp))
                    }
                }
                if (showMini) MiniPlayer()
                if (!rail && nav) Navigation(false)
            }
        }
    }
}

@Composable
private fun Navigation(rail: Boolean) {
    val model = ui
    val destinations = if (model.options[Pref.online]) linkedMapOf(
        Page.Home to R.drawable.ic_home, Page.Online to R.drawable.ic_radio, Page.Search to R.drawable.ic_search,
        Page.Library to R.drawable.ic_library, Page.Playlists to R.drawable.ic_lists,
    ) else primaryPages
    @Composable fun NavItem(page: Page, icon: Int, modifier: Modifier) {
        val selected = if (model.route.page == Page.Online) page == Page.Online else model.root == page
        val tint by animateColorAsState(if (selected) colors.primary else colors.onSurfaceVariant,
            tween(if (LocalMotion.current) 120 else 0), label = "selected tab")
        Column(modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Tab) { model.home(page) }
            .semantics(mergeDescendants = true) { this.selected = selected }
            .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
            val labels = LocalLabels.current
            Glyph(icon, if (labels) null else page.name, tint = tint)
            if (labels) Text(page.name, Modifier.padding(horizontal = 3.dp), color = tint, style = type.labelSmall,
                textAlign = TextAlign.Center, maxLines = 1,
                autoSize = if (largeText || destinations.size == 5) TextAutoSize.StepBased(8.sp, 11.sp, .25.sp) else null)
        }
    }
    if (rail) {
        Column(Modifier.width(92.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.suna), "Suna", Modifier.size(76.dp))
            destinations.forEach { (page, icon) -> NavItem(page, icon, Modifier.fillMaxWidth()) }
        }
    } else Row(Modifier.fillMaxWidth().padding(horizontal = if (largeText) 2.dp else 8.dp)) {
        destinations.forEach { (page, icon) -> NavItem(page, icon, Modifier.weight(1f)) }
    }
}

private class LocalTree : OpenDocumentTree() {
    override fun createIntent(context: android.content.Context, input: android.net.Uri?) =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}
private class LocalOpen : OpenDocument() {
    override fun createIntent(context: android.content.Context, input: Array<String>) =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}
private class LocalSave : CreateDocument("application/octet-stream") {
    override fun createIntent(context: android.content.Context, input: String) =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true).apply {
            val extension = input.substringAfterLast('.')
            com.suna.player.online.OriginalType.entries.firstOrNull { it.extension == extension }?.let { type = it.mime }
        }
}

@Composable
internal fun FileRequests() {
    val model = ui
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = rememberLauncherForActivityResult(remember { RequestMultiplePermissions() }) {
        model.picker.finish()
        model.welcome()
        if (!model.access.any) model.catalog.report("No files shared. Choose a folder any time in Settings.")
    }
    val tree = rememberLauncherForActivityResult(remember { LocalTree() }, model::documentResult)
    val open = rememberLauncherForActivityResult(remember { LocalOpen() }, model::documentResult)
    val save = rememberLauncherForActivityResult(remember { LocalSave() }, model::documentResult)
    val target = model.picker.pending
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        model.picker.started(target)
        try {
            when (target.action) {
                FileAction.Permissions -> {
                    val requested = permissions()
                    val denied = requested.filter { context.checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
                    if (model.access.full ||
                        (model.options[Pref.welcomed] && !model.access.partial && denied.isNotEmpty() &&
                        denied.none { activity?.shouldShowRequestPermissionRationale(it) == true } &&
                        model.options[Pref.asked])) {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ("package:" + context.packageName).toUri()))
                        model.picker.finish()
                    } else {
                        model.set(Pref.asked, true)
                        permission.launch(requested)
                    }
                }
                FileAction.Folder -> tree.launch(null)
                FileAction.Cover -> open.launch(arrayOf("image/*"))
                FileAction.Lyrics, FileAction.Subtitle, FileAction.Import, FileAction.Restore -> open.launch(arrayOf("*/*"))
                FileAction.Original -> save.launch(target.name)
                FileAction.Backup -> save.launch("suna-library.json")
                FileAction.Export -> save.launch(target.name.replace('/', '_') + ".m3u8")
            }
        } catch (_: android.content.ActivityNotFoundException) {
            model.catalog.report("This device has no document picker")
            model.picker.finish()
            if (target.action == FileAction.Original) model.download.cancel()
        }
    }
}

@Composable
fun Prompt(prompt: Request) {
    val model = ui
    var text by remember(prompt) { mutableStateOf(prompt.value.orEmpty()) }
    AlertDialog(onDismissRequest = { model.request = null },
        title = { Text(prompt.title, style = type.headlineSmall) },
        text = {
            if (prompt.value == null) Text(prompt.hint)
            else OutlinedTextField(text, { text = it.take(140) }, singleLine = true,
                label = { Text(prompt.hint) }, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            TextButton(onClick = {
                model.request = null
                prompt.confirmed(text.trim())
            }, enabled = prompt.value == null || text.isNotBlank()) { Text(prompt.button) }
        },
        dismissButton = { TextButton({ model.request = null }) { Text("Cancel") } })
}
