package app.nexavideo

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.ai.Assistant
import app.nexavideo.authentication.*
import app.nexavideo.core.*
import app.nexavideo.designsystem.*
import app.nexavideo.domain.*
import app.nexavideo.library.*
import app.nexavideo.network.YouTube
import app.nexavideo.settings.*
import app.nexavideo.home.Home
import app.nexavideo.search.Search
import app.nexavideo.channels.Channel
import app.nexavideo.player.Watch
import app.nexavideo.shorts.Shorts
import app.nexavideo.profile.Profile
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import javax.inject.Inject

@HiltAndroidApp
class NexaApp : Application(), coil.ImageLoaderFactory {
    override fun newImageLoader(): coil.ImageLoader = app.nexavideo.performance.imageLoader(this)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model by viewModels<MainViewModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Nexa(model) }
    }
}

enum class Screen(val label: String) {
    HOME("NexaVideo"), SEARCH("NexaSearch"), SHORTS("NexaShorts"), AI("NexaAI"),
    LIBRARY("Biblioteca"), SETTINGS("Preferências"), PROFILE("Sua conta"),
    WATCH("NexaPlayer"), CHANNEL("Canal"), PLAYLIST("Playlist")
}

class Route(val screen: Screen, val item: Item? = null, val text: String = "") {
    val key = java.util.UUID.randomUUID().toString()
}

@HiltViewModel
class MainViewModel @Inject constructor(
    val library: Library, val settings: Settings, val session: Session, youtube: YouTube
) : ViewModel() {
    val catalog: Catalog = youtube
    val stack = mutableStateListOf(Route(Screen.HOME))
    var revision by mutableIntStateOf(0)
    val messages = SnackbarHostState()
    fun go(screen: Screen, item: Item? = null, text: String = "") {
        if (stack.last().screen == screen && stack.last().item == item && stack.last().text == text) return
        if (stack.size >= 12) stack.removeAt(1)
        stack.add(Route(screen, item, text))
    }
    fun tab(index: Int) {
        stack.clear()
        stack.add(Route(Screen.HOME))
        if (index != 0) go(Screen.entries[index])
    }
    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    fun open(item: Item) {
        when (item.kind) {
            Kind.CHANNEL -> go(Screen.CHANNEL, item)
            Kind.PLAYLIST -> go(Screen.PLAYLIST, item)
            Kind.VIDEO -> go(Screen.WATCH, item)
            else -> Unit
        }
    }
}

val LocalModel = staticCompositionLocalOf<MainViewModel> { error("Missing view model") }
val LocalPrefs = staticCompositionLocalOf<Prefs> { error("Missing preferences") }

@Composable
fun Nexa(vm: MainViewModel) {
    val prefs by vm.settings.prefs.collectAsStateWithLifecycle()
    val account by vm.session.state.collectAsStateWithLifecycle()
    var intro by rememberSaveable { mutableStateOf(true) }
    val current = vm.stack.last()
    val screen = current.screen
    val canBack = vm.stack.size > 1
    BackHandler(canBack) { vm.back() }
    LaunchedEffect(prefs.reduced, prefs.saver, prefs.battery, prefs.motion) {
        if (!prefs.reduced && !prefs.saver && !prefs.battery) delay((620 * prefs.motion).toLong())
        intro = false
    }
    var owner by remember { mutableStateOf(account.email) }
    LaunchedEffect(account.email, account.canRead) {
        if (owner != account.email || !account.canRead) {
            vm.stack.removeAll { it.item != null }
            owner = account.email
        }
    }
    CompositionLocalProvider(LocalModel provides vm, LocalPrefs provides prefs) {
        NexaTheme(prefs) {
            Scaffold(
                topBar = {
                    Box(Modifier.statusBarsPadding()) {
                        Header(screen.label, if (canBack) vm::back else null,
                            { vm.go(Screen.PROFILE) }, { vm.go(Screen.SETTINGS) })
                    }
                },
                bottomBar = {
                    if (screen.ordinal < 5) Box(Modifier.navigationBarsPadding()) {
                        Dock(screen.ordinal, vm::tab)
                    }
                },
                snackbarHost = { SnackbarHost(vm.messages) }
            ) { padding ->
                val holder = rememberSaveableStateHolder()
                val keys = vm.stack.map { it.key }
                var oldKeys by remember { mutableStateOf(keys) }
                LaunchedEffect(keys) {
                    (oldKeys - keys.toSet()).forEach(holder::removeState)
                    oldKeys = keys
                }
                Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
                    holder.SaveableStateProvider(current.key) {
                        key(account.email, account.canRead, vm.revision) {
                            when (screen) {
                                Screen.HOME -> Home()
                                Screen.SEARCH -> Search(current.text)
                                Screen.SHORTS -> Shorts()
                                Screen.AI -> Assistant(vm.library, prefs.interests,
                                    { vm.go(Screen.SEARCH, text = it) }, vm.catalog, vm::open)
                                Screen.LIBRARY -> LibraryScreen(vm.library, vm::open)
                                Screen.PROFILE -> Profile()
                                Screen.SETTINGS -> SettingsScreen(vm.settings, vm.library) { vm.catalog.clearCache(); vm.tab(0) }
                                Screen.CHANNEL -> Channel(requireNotNull(current.item))
                                Screen.WATCH -> Watch(requireNotNull(current.item), current.text == "comments")
                                Screen.PLAYLIST -> Feed(Query(Source.PLAYLIST, id = requireNotNull(current.item).id)) {
                                    Heading(current.item.title)
                                }
                            }
                        }
                    }
                }
            }
            if (intro) Intro()
        }
    }
}
