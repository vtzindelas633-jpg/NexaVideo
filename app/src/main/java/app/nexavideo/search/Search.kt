package app.nexavideo.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.*
import app.nexavideo.core.*
import app.nexavideo.domain.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

internal fun normalizeSearch(input: String) = input.trim()
    .replace(Regex("^(?:por favor,? )?(?:encontre|pesquise|busque|procure|mostre|quero ver|quero aprender) +", RegexOption.IGNORE_CASE), "")
    .replace(Regex("^vídeos? (?:para |sobre |de )?", RegexOption.IGNORE_CASE), "")
    .trim().ifEmpty { input.trim() }.take(300)

@Composable
fun Search(initial: String) {
    val vm = LocalModel.current
    val prefs = LocalPrefs.current
    val history by vm.library.searches.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var text by rememberSaveable { mutableStateOf(initial) }
    var type by rememberSaveable { mutableIntStateOf(0) }
    var duration by rememberSaveable { mutableIntStateOf(0) }
    var date by rememberSaveable { mutableIntStateOf(0) }
    val orders = listOf("relevance", "viewCount", "date")
    var order by rememberSaveable { mutableIntStateOf(orders.indexOf(prefs.order).coerceAtLeast(0)) }
    var category by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf<Query?>(null) }
    fun submit(input: String) {
        if (input.isBlank()) return
        text = input.trim().take(300)
        val value = text
        focus.clearFocus()
        expanded = false
        youtubeId(value)?.let { id ->
            vm.open(Item(id, "YouTube · $id", image = "https://i.ytimg.com/vi/$id/mqdefault.jpg"))
            return
        }
        scope.launch { vm.library.search(value) }
        query = Query(Source.SEARCH, normalizeSearch(value), kind = Kind.entries[type],
            category = if (type == 0) category else "", order = orders[order],
            duration = if (type == 0) listOf("", "short", "medium", "long")[duration] else "",
            after = if (date == 0) "" else Instant.now().minus(listOf(0L, 1L, 7L, 30L, 365L)[date], ChronoUnit.DAYS).toString(),
            language = prefs.language)
    }
    LaunchedEffect(Unit) { if (initial.isNotBlank() && text == initial && query == null) submit(initial) }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()?.let(::submit)
    }
    Feed(query) {
        OutlinedTextField(text, { text = it.take(300); query = null }, Modifier.fillMaxWidth(),
            label = { Text("Buscar ou colar link do YouTube") }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit(text) }),
            trailingIcon = {
                Row {
                    IconButton({
                        try {
                            voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (prefs.language == "pt") "pt-BR" else prefs.language))
                        } catch (_: Exception) {
                            scope.launch { vm.messages.showSnackbar("Reconhecimento por voz indisponível.") }
                        }
                    }) { Icon(Icons.Default.Mic, "Pesquisar por voz") }
                    IconButton({ submit(text) }, enabled = text.isNotBlank()) { Icon(Icons.Default.Search, "Pesquisar") }
                }
            })
        Row {
            TextButton({ expanded = !expanded }) { Text(if (expanded) "Fechar filtros" else "Filtros") }
            if (expanded) Button({ submit(text) }, enabled = text.isNotBlank()) { Text("Aplicar e buscar") }
        }
        if (expanded) {
            Chips(listOf("Vídeos", "Canais", "Playlists"), type) { type = it }
            Chips(listOf("Relevância", "Popularidade", "Mais novos"), order) { order = it }
            Chips(listOf("Qualquer data", "24 horas", "Semana", "Mês", "Ano"), date) { date = it }
            if (type == 0) {
                Chips(listOf("Duração", "< 4 min", "4 a 20 min", "> 20 min"), duration) { duration = it }
                val categories = pages(Query(Source.CATEGORIES, language = prefs.language))
                Chips(listOf("Todas") + categories.rows.map { it.title },
                    categories.rows.indexOfFirst { it.id == category } + 1) {
                    category = categories.rows.getOrNull(it - 1)?.id.orEmpty()
                }
                categories.error?.let { Retry(it) { scope.launch { categories.fetch(true) } } }
            }
        }
        if (query == null) {
            val suggestions = (history + prefs.interests.split(',', ';')).map { it.trim() }
                .distinct().filter { it.isNotEmpty() && it.contains(text.trim(), ignoreCase = true) }.take(8)
            if (suggestions.isNotEmpty()) Heading("Sugestões locais")
            suggestions.forEach { TextButton({ submit(it) }) { Text(it) } }
        }
    }
}
