package app.nexavideo.home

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
import app.nexavideo.designsystem.*
import app.nexavideo.domain.*

@Composable
fun Home() {
    val vm = LocalModel.current
    val prefs = LocalPrefs.current
    val account by vm.session.state.collectAsStateWithLifecycle()
    val recent by vm.library.recent.collectAsStateWithLifecycle(emptyList())
    val topics = prefs.interests.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
    val categories = prefs.categories.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val tabs = listOf("Em alta", "Recentes", "Ao vivo", "Inscrições", "Canais") + topics + categories.map { app.nexavideo.settings.videoCategories[it] ?: "Categoria $it" }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val index = selected.coerceIn(tabs.indices)
    val query = when (index) {
        0 -> Query(Source.POPULAR)
        1 -> Query(Source.SEARCH, order = "date")
        2 -> Query(Source.LIVE)
        3 -> if (account.canRead) Query(Source.SUBSCRIPTION_VIDEOS) else null
        4 -> Query(Source.SEARCH, text = topics.firstOrNull() ?: "Brasil", kind = Kind.CHANNEL)
        in 5 until 5 + topics.size -> Query(Source.SEARCH, text = topics[index - 5])
        else -> Query(Source.POPULAR, category = categories[index - 5 - topics.size])
    }
    Feed(query?.copy(language = prefs.language)) {
        Chips(tabs, index) { selected = it }
        if (index == 0 && recent.isNotEmpty()) {
            Heading("Continuar assistindo")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(recent.take(8)) { video ->
                    Box(Modifier.width(230.dp)) {
                        CardVideo(video, false, prefs.saver) { vm.open(video) }
                    }
                }
            }
        }
        Heading(tabs[index] + " · YouTube")
        if (index == 3 && query != null) Text("Até dois envios por canal, em grupos de cinco inscrições.")
        if (query == null) Button({ vm.go(Screen.PROFILE) }) { Text("Conectar ao YouTube") }
    }
}
