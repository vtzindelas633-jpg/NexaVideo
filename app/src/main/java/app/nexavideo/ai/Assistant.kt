package app.nexavideo.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.domain.*
import app.nexavideo.library.Library
import kotlinx.coroutines.*

private data class Turn(val input: String, val reply: Reply)

@Composable
fun Assistant(
    library: Library,
    interests: String,
    search: (String) -> Unit,
    catalog: Catalog,
    open: (Item) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val chat = remember { mutableStateListOf<Turn>() }
    var cloud by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val state = rememberLazyListState()
    val previous = chat.lastOrNull { it.reply.searches.isNotEmpty() }?.reply?.topic.orEmpty()
    val suggestions = remember(interests) {
        listOf("Plano de estudos de programação", "Organize minhas notas", "Resuma ") +
            interests.split(',', ';').map { it.trim() }.filter { it.isNotBlank() }.take(6).map { "Lista de vídeos sobre $it" }
    }

    fun send(remote: Boolean) {
        val prompt = input.trim()
        if (prompt.isEmpty() || busy) return
        busy = true
        focus.clearFocus()
        scope.launch {
            try {
                val reply = if (remote) Reply("Gemini · " + gemini(requireNotNull(endpoint(url)), token, prompt))
                    else withContext(Dispatchers.Default) { respond(prompt, previous) }
                chat.add(Turn(prompt, reply))
                input = ""
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                chat.add(Turn(prompt, Reply("Não foi possível responder. Confira a conexão e o endereço do proxy ou tente o modo local.")))
            } finally {
                busy = false
                if (chat.size > 12) chat.removeAt(0)
            }
            state.scrollToItem(0)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LazyColumn(Modifier.weight(1f), state, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Assistente local · por regras", color = MaterialTheme.colorScheme.primary)
                if (chat.isEmpty()) Text("Peça um plano, uma lista temática ou um resumo de texto que você tem direito de usar. A conversa é temporária.")
                else TextButton({ chat.clear(); input = ""; token = ""; url = "" }, enabled = !busy) { Text("Limpar conversa e conexão") }
            }
            items(chat.asReversed()) { turn ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(turn.input.take(140), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        SelectionContainer { Text(turn.reply.answer, Modifier.padding(14.dp)) }
                    }
                    if (turn === chat.lastOrNull()) {
                        val reply = turn.reply
                        if (reply.notes) Notes(library, reply.topic, open)
                        if (reply.searches.isNotEmpty()) {
                            reply.searches.forEach { query ->
                                TextButton({ search(query) }) { Text("Buscar no YouTube · $query") }
                            }
                            if (reply.searches.size == 1) {
                                TextButton({ input = "Plano de estudos sobre isso"; send(false) }, enabled = !busy) { Text("Montar plano") }
                            }
                            key(turn) { Collection(reply.topic, catalog, library, open) }
                        }
                    }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(suggestions) { option ->
                AssistChip({ input = option }, { Text(option.trim()) }, enabled = !busy)
            }
        }
        OutlinedTextField(input, { input = it.take(10000) }, Modifier.fillMaxWidth(),
            enabled = !busy, maxLines = 4, label = { Text("Seu pedido ou texto") })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ cloud = true }, enabled = !busy) { Text("Gemini opcional") }
            Button({ send(false) }, enabled = !busy && input.isNotBlank()) { Text("Enviar local") }
        }
    }
    if (cloud) {
        AlertDialog(
            onDismissRequest = { cloud = false },
            title = { Text("Usar Gemini desta vez?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("O proxy escolhido e o Google receberão apenas o pedido atual e dados técnicos da conexão. Confira quem opera o proxy. Evite dados pessoais e conteúdo do YouTube. A resposta pode conter erros.")
                    OutlinedTextField(url, { url = it.take(512) }, label = { Text("Proxy HTTPS") }, singleLine = true)
                    OutlinedTextField(token, { token = it.take(512) }, label = { Text("Token do proxy") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Text("Não use a chave do Gemini aqui. O endereço e o token ficam só na memória desta tela.")
                    Text(if (input.isBlank()) "Escreva o pedido no campo da conversa." else input)
                }
            },
            confirmButton = {
                TextButton({ cloud = false; send(true) },
                    enabled = endpoint(url) != null && token.matches(Regex("[A-Za-z0-9._~-]{16,512}")) && input.isNotBlank()
                ) { Text("Autorizar e enviar") }
            },
            dismissButton = { TextButton({ cloud = false }) { Text("Voltar") } }
        )
    }
}

@Composable
private fun Collection(topic: String, catalog: Catalog, library: Library, open: (Item) -> Unit) {
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf<List<Item>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Item>() }
    val name = topic.replace(',', ' ').trim().take(80)
    if (results.isEmpty()) {
        OutlinedButton({
            busy = true
            scope.launch {
                try {
                    results = withTimeout(30000) { catalog.load(Query(Source.SEARCH, topic)).items.take(6) }
                    selected.addAll(results)
                    status = if (results.isEmpty()) "Sem vídeos disponíveis." else ""
                } catch (_: TimeoutCancellationException) {
                    status = "Tempo esgotado. Tente novamente."
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    status = "Confira sua chave do YouTube, a cota e a conexão."
                } finally { busy = false }
            }
        }, enabled = !busy && name.isNotBlank()) { Text("Buscar no YouTube para criar coleção") }
    } else {
        results.forEach { item ->
            Row {
                Checkbox(item in selected, { if (it) selected.add(item) else selected.remove(item) }, enabled = !busy)
                TextButton({ open(item) }) { Text(item.title, maxLines = 2) }
            }
        }
        Button({
            busy = true
            scope.launch {
                try {
                    status = if (library.collect(name, selected.toList())) "Coleção salva no aparelho."
                        else "Falha ao salvar. Verifique o armazenamento."
                } finally { busy = false }
            }
        }, enabled = !busy && selected.isNotEmpty()) { Text("Salvar em $name · ${selected.size}") }
    }
    if (busy) LinearProgressIndicator()
    if (status.isNotBlank()) Text(status)
}

@Composable
private fun Notes(library: Library, filter: String, open: (Item) -> Unit) {
    val notes by library.notes.collectAsStateWithLifecycle(emptyList())
    val groups by produceState<Map<String, List<Pair<Item, String>>>>(emptyMap(), notes, filter) {
        value = withContext(Dispatchers.Default) {
            notes.filter { (item, text) -> item.title.contains(filter, true) || text.contains(filter, true) }
                .take(30).groupBy { keywords(it.second).firstOrNull() ?: "Outras" }
        }
    }
    if (groups.isEmpty()) Text("Nenhuma anotação encontrada.")
    else {
        Text("Até 30 notas, agrupadas pela palavra mais frequente.")
        groups.forEach { (topic, entries) ->
            Text(topic, style = MaterialTheme.typography.titleMedium)
            entries.forEach { (item, note) ->
                TextButton({ open(item) }) { Text(item.title, maxLines = 1) }
                Text(note.take(180))
            }
        }
    }
}
