package app.nexavideo.core

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.*
import app.nexavideo.designsystem.*
import app.nexavideo.domain.*
import kotlinx.coroutines.*
import java.io.IOException

fun failure(e: Exception): String = when (e) {
    is TimeoutCancellationException -> "Tempo esgotado. Verifique sua conexão."
    is CancellationException -> throw e
    is IOException -> e.message?.takeIf { !it.contains("http") } ?: "Verifique a conexão e tente novamente."
    else -> "Não foi possível concluir. Tente novamente."
}

class Pages(private val catalog: Catalog, val query: Query) {
    var rows by mutableStateOf<List<Item>>(emptyList())
        private set
    var next by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private val seen = mutableSetOf<String>()
    suspend fun fetch(reset: Boolean = false) {
        if (busy) return
        busy = true
        error = null
        try {
            val page = withTimeout(30000) { catalog.load(query, if (reset) null else next) }
            currentCoroutineContext().ensureActive()
            if (reset) seen.clear()
            rows = ((if (reset) emptyList() else rows) + page.items).distinctBy { it.kind to it.id }
            next = page.next?.takeIf { it.isNotBlank() && seen.add(it) }
        } catch (e: Exception) {
            error = failure(e)
        } finally { busy = false }
    }
}

@Composable
fun pages(q: Query): Pages {
    val catalog = LocalModel.current.catalog
    val data = remember(q) { Pages(catalog, q) }
    LaunchedEffect(data) { data.fetch(true) }
    return data
}

@Composable
fun Heading(text: String) {
    Text(text, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
}

@Composable
fun Chips(options: List<String>, selected: Int, choose: (Int) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.size) { i -> FilterChip(i == selected, { choose(i) }, { Text(options[i]) }) }
    }
}

@Composable
fun Retry(message: String, retry: () -> Unit) {
    val vm = LocalModel.current
    Column(Modifier.padding(vertical = 12.dp)) {
        Text(message, color = MaterialTheme.colorScheme.error)
        if (message.contains("Adicione a chave")) {
            TextButton({ vm.go(Screen.SEARCH) }) { Text("Abrir link do YouTube sem chave") }
        }
        Row {
            TextButton(retry) { Text("Tentar de novo") }
            TextButton({ vm.go(Screen.SETTINGS) }) { Text("Configurar API") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Feed(query: Query?, header: @Composable ColumnScope.() -> Unit = {}) {
    val vm = LocalModel.current
    val prefs = LocalPrefs.current
    val access by vm.session.state.collectAsStateWithLifecycle()
    val scope = key(query) { rememberCoroutineScope() }
    val data = query?.let { pages(it) }
    val grid = prefs.grid && query?.source == Source.POPULAR
    val state = key(query) { rememberLazyGridState() }
    PullToRefreshBox(data?.busy == true && data.rows.isNotEmpty() && data.next == null,
        { vm.catalog.clearCache(); scope.launch { data?.fetch(true) } }) {
        LazyVerticalGrid(
            columns = if (grid) GridCells.Adaptive(155.dp) else GridCells.Fixed(1),
            state = state, contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Column { header() } }
            if (data != null) {
                items(data.rows, key = { it.kind.name + it.id }) { item ->
                    Column {
                        CardVideo(item, prefs.compact && !grid, prefs.saver) { vm.open(item) }
                        if (query?.source == Source.MY_PLAYLISTS && access.canWrite) {
                            var editing by remember { mutableStateOf(false) }
                            TextButton({ editing = true }) { Text("Editar nome") }
                            if (editing) EditDialog("Renomear playlist", item.title, 150, { editing = false }) {
                                vm.catalog.renamePlaylist(item.id, it)
                                scope.launch { data.fetch(true) }
                            }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        val message = data.error
                        when {
                            message != null -> Retry(message) { scope.launch { data.fetch(data.rows.isEmpty()) } }
                            data.busy && data.rows.isEmpty() -> LoadingCards()
                            data.busy -> LinearProgressIndicator(Modifier.fillMaxWidth())
                            data.next != null -> {
                                if (!prefs.saver && !prefs.battery && data.rows.isNotEmpty()) {
                                    LaunchedEffect(data.next) { scope.launch { data.fetch() } }
                                }
                                TextButton({ scope.launch { data.fetch() } }) { Text("Carregar mais") }
                            }
                            data.rows.isEmpty() -> Text("Nenhum resultado disponível.")
                        }
                        Text("Conteúdo do YouTube", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
