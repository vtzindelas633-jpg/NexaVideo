package app.nexavideo.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.*
import app.nexavideo.core.*
import app.nexavideo.designsystem.CardVideo
import app.nexavideo.domain.*
import kotlinx.coroutines.launch

@Composable
fun Playback(video: Item, modifier: Modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9)) {
    val vm = LocalModel.current
    val prefs = LocalPrefs.current
    val scope = rememberCoroutineScope()
    var position by remember(video.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(video.id) { position = if (video.live) 0 else vm.library.position(video.id) }
    position?.let { start ->
        Player(video.id, modifier, startSeconds = start, autoplay = !prefs.saver && !prefs.battery) {
            scope.launch { vm.library.progress(video, it) }
        }
    }
}

@Composable
fun Watch(initial: Item, comments: Boolean) {
    val vm = LocalModel.current
    val prefs = LocalPrefs.current
    val scope = rememberCoroutineScope()
    val details = pages(Query(Source.VIDEO, id = initial.id))
    val video = details.rows.firstOrNull() ?: initial
    var tab by rememberSaveable { mutableIntStateOf(if (comments) 1 else 0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    val account by vm.session.state.collectAsStateWithLifecycle()
    val list = when (tab) {
        1 -> pages(Query(Source.COMMENTS, id = video.id))
        2 -> pages(Query(Source.SEARCH, text = video.title.take(90), language = prefs.language))
        else -> null
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth >= 540.dp
        val media = remember(video.id) { movableContentOf<Item> { Playback(it) } }
        val info: @Composable () -> Unit = {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(video.title, style = MaterialTheme.typography.titleMedium)
                    Text(listOfNotNull(video.views.takeIf(String::isNotEmpty)?.let { "$it visualizações" },
                        video.published.take(10), "YouTube").joinToString("  ·  "), style = MaterialTheme.typography.bodySmall)
                    details.error?.let { Retry(it) { scope.launch { details.fetch(true) } } }
                    if (!details.busy && details.error == null && details.rows.isEmpty()) Text("Vídeo privado ou indisponível.")
                    VideoActions(video)
                    Chips(listOf("Descrição", "Comentários", "Relacionados"), tab) { tab = it }
                    when (tab) {
                        0 -> {
                            Text(video.description.ifBlank { "Sem descrição." }, maxLines = if (expanded) Int.MAX_VALUE else 5)
                            if (video.description.isNotEmpty()) TextButton({ expanded = !expanded }) {
                                Text(if (expanded) "Recolher" else "Ler descrição completa")
                            }
                        }
                        1 -> Button({ if (account.canWrite) writing = true else vm.go(Screen.PROFILE) }) { Text("Comentar") }
                        2 -> Text("Busca pelo título no YouTube")
                    }
                }
                if (list != null) {
                    items(list.rows.filterNot { it.id == video.id }, key = { it.id }) { item ->
                        if (tab == 1) {
                            Column(Modifier.padding(vertical = 8.dp)) {
                                Text(item.channel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                Text(item.title)
                            }
                        } else CardVideo(item, true, prefs.saver) { vm.open(item) }
                    }
                    item {
                        when {
                            list.busy -> LinearProgressIndicator()
                            list.error != null -> Retry(list.error.orEmpty()) { scope.launch { list.fetch() } }
                            list.next != null -> TextButton({ scope.launch { list.fetch() } }) { Text("Carregar mais") }
                            list.rows.isEmpty() -> Text("Nenhum resultado.")
                        }
                    }
                }
            }
        }
        if (wide) Row {
            Box(Modifier.weight(1.15f)) { media(video) }
            Box(Modifier.weight(1f)) { info() }
        } else Column { media(video); Box(Modifier.weight(1f)) { info() } }
    }
    if (writing) EditDialog("Comentário público", "", 10000, { writing = false }) {
        vm.catalog.comment(video.id, it)
        scope.launch { list?.fetch(true) }
    }
}
