package app.nexavideo.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.ImeAction
import app.nexavideo.search.youtubeId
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
    val customKey by vm.settings.customKey.collectAsStateWithLifecycle(initialValue = false)
    val configured = account.canRead || BuildConfig.YOUTUBE_API_KEY.isNotEmpty() || customKey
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
    Feed(query?.takeIf { configured }?.copy(language = prefs.language)) {
        if (configured) Chips(tabs, index) { selected = it } else QuickStart()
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
        if (configured) Heading(tabs[index] + " · YouTube")
        if (configured && index == 3 && query != null) Text("Até dois envios por canal, em grupos de cinco inscrições.")
        if (configured && query == null) Button({ vm.go(Screen.PROFILE) }) { Text("Conectar ao YouTube") }
    }
}

@Composable
private fun QuickStart() {
    val vm = LocalModel.current
    val colors = MaterialTheme.colorScheme
    var link by rememberSaveable { mutableStateOf("") }
    val id = youtubeId(link)
    fun play() {
        if (id != null) vm.open(Item(id, "YouTube · $id"))
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).background(
            Brush.linearGradient(listOf(colors.primaryContainer, colors.secondaryContainer)),
            RoundedCornerShape(28.dp)
        ).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("NEXAPLAYER   /   YOUTUBE", style = MaterialTheme.typography.labelMedium)
        Text("O que você quer assistir?", style = MaterialTheme.typography.headlineMedium)
        Text("Cole o link de um vídeo público para abrir o player sem conectar uma conta.")
        OutlinedTextField(link, { link = it.take(1024) }, Modifier.fillMaxWidth(),
            label = { Text("Link do YouTube") }, singleLine = true,
            isError = link.isNotBlank() && id == null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { play() }))
        Button(::play, Modifier.fillMaxWidth(), enabled = id != null) { Text("Abrir no NexaPlayer") }
    }
    Heading("Descubra novos vídeos")
    Text("Ative a pesquisa e o catálogo com uma chave da API ou autorize o acesso ao YouTube.")
    Spacer(Modifier.height(12.dp))
    OutlinedButton({ vm.go(Screen.SETTINGS) }, Modifier.fillMaxWidth()) { Text("Configurar chave de API") }
    TextButton({ vm.go(Screen.PROFILE) }, Modifier.fillMaxWidth()) { Text("Conectar conta Google") }
}
