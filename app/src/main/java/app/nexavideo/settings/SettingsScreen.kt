package app.nexavideo.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.BuildConfig
import app.nexavideo.library.Library
import coil.imageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val videoCategories = mapOf(
    "1" to "Cinema", "2" to "Automóveis", "10" to "Música", "15" to "Animais",
    "17" to "Esportes", "19" to "Viagens", "20" to "Jogos", "22" to "Pessoas",
    "23" to "Humor", "24" to "Entretenimento", "25" to "Notícias", "26" to "Estilo",
    "27" to "Educação", "28" to "Ciência e tecnologia"
)

private val palette = mapOf(
    0xFF4285FFL to "Azul", 0xFFAB7BFFL to "Violeta", 0xFF36D6B3L to "Turquesa",
    0xFFFFB453L to "Âmbar", 0xFFEF79ABL to "Rosa", 0xFF73D4FFL to "Celeste"
)

@Composable
@OptIn(coil.annotation.ExperimentalCoilApi::class)
fun SettingsScreen(settings: Settings, library: Library, onKeyChanged: () -> Unit) {
    val prefs by settings.prefs.collectAsStateWithLifecycle()
    val custom by settings.customKey.collectAsStateWithLifecycle(false)
    val error by settings.error.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var key by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var interests by remember(prefs.interests) { mutableStateOf(prefs.interests) }
    var motion by remember(prefs.motion) { mutableFloatStateOf(prefs.motion) }
    fun change(update: (Prefs) -> Prefs) { scope.launch { settings.update(update) } }
    fun saveKey(value: String) {
        scope.launch {
            if (settings.setKey(value)) {
                key = ""
                onKeyChanged()
            }
        }
    }
    suspend fun clearCache() = withContext(Dispatchers.IO) {
        try {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
            true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            false
        }
    }
    fun visit(file: String) {
        try {
            uri.openUri("https://github.com/vtzindelas633-jpg/NexaVideo/blob/main/$file.md")
        } catch (_: Exception) {
            message = "Não foi possível abrir o navegador."
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Section("YouTube Data API")
        Text(when {
            custom -> "Usando a chave protegida deste dispositivo."
            BuildConfig.YOUTUBE_API_KEY.isNotBlank() -> "Usando a chave configurada no aplicativo."
            else -> "Para navegar sem login, cadastre uma chave restrita do Google Cloud."
        })
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim().take(128) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Chave de API") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { saveKey(key) }, enabled = key.matches(Regex("[A-Za-z0-9_-]{20,128}"))) { Text("Salvar chave") }
            if (custom) TextButton(onClick = { saveKey("") }) { Text("Remover") }
            else TextButton(onClick = { visit("README") }) { Text("Como obter") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Section("Aparência")
        Options(listOf("Claro", "Escuro", "AMOLED").associateWith { it }, prefs.theme) { value ->
            change { it.copy(theme = value) }
        }
        Swatches("Cor principal", prefs.primary) { value -> change { it.copy(primary = value) } }
        Swatches("Cor secundária", prefs.secondary) { value -> change { it.copy(secondary = value) } }
        Toggle("Cartões compactos", prefs.compact) { value -> change { it.copy(compact = value) } }
        Toggle("Início em grade", prefs.grid) { value -> change { it.copy(grid = value) } }
        Text("Intensidade das animações · ${(motion * 100).toInt()}%")
        Slider(value = motion, onValueChange = { motion = it }, steps = 3,
            onValueChangeFinished = { change { it.copy(motion = motion) } })
        Toggle("Reduzir efeitos visuais", prefs.reduced) { value -> change { it.copy(reduced = value) } }
        Section("Descoberta")
        Text("Categorias favoritas")
        val selected = prefs.categories.split(',').filter(String::isNotBlank)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            videoCategories.forEach { (id, name) ->
                FilterChip(id in selected, {
                    change { old ->
                        val ids = old.categories.split(',').filter(String::isNotBlank)
                        old.copy(categories = (if (id in ids) ids - id else ids + id).joinToString(","))
                    }
                }, { Text(name) })
            }
        }
        OutlinedTextField(
            interests, { interests = it.take(300) }, Modifier.fillMaxWidth(),
            label = { Text("Interesses separados por vírgulas") },
            placeholder = { Text("Astronomia, música brasileira") }
        )
        FilledTonalButton(onClick = { change { it.copy(interests = interests) } }, enabled = interests.trim() != prefs.interests) {
            Text("Salvar interesses")
        }
        Text("Idioma preferido dos vídeos")
        Options(mapOf("pt" to "Português", "en" to "English", "es" to "Español"), prefs.language) { value ->
            change { it.copy(language = value) }
        }
        Text("Ordenar pesquisa por")
        Options(mapOf("relevance" to "Relevância", "viewCount" to "Popularidade", "date" to "Data"), prefs.order) { value ->
            change { it.copy(order = value) }
        }
        Section("NexaSaver")
        Toggle("Economia de dados", prefs.saver) { value -> change { it.copy(saver = value) } }
        Toggle("Economia de bateria", prefs.battery) { value -> change { it.copy(battery = value) } }
        Text("A qualidade de reprodução continua sob controle do player do YouTube.", style = MaterialTheme.typography.bodySmall)
        Section("Dados locais")
        TextButton(onClick = { scope.launch { message = if (clearCache()) "Cache de imagens limpo." else "Erro ao limpar o cache." } }) {
            Text("Limpar cache de imagens")
        }
        TextButton(onClick = { scope.launch {
            message = if (library.clearSearches()) "Histórico de busca apagado." else "Erro ao apagar as buscas."
        } }) { Text("Apagar buscas") }
        TextButton(onClick = { confirm = true }) { Text("Apagar biblioteca e preferências", color = MaterialTheme.colorScheme.error) }
        if (message.isNotBlank()) Text(message)
        TextButton(onClick = { visit("PRIVACIDADE") }) { Text("Privacidade") }
        TextButton(onClick = { visit("TERMOS") }) { Text("Termos de utilização") }
        Spacer(Modifier.height(32.dp))
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Apagar dados locais?") },
        text = { Text("A biblioteca, as buscas, o cache de imagens, as preferências e a chave local serão excluídos. A conta do YouTube permanece conectada. Para revogar o acesso, abra Sua conta.") },
        confirmButton = {
            Button(onClick = { scope.launch {
                val cleared = library.clearAll()
                val reset = settings.clear()
                val cache = clearCache()
                confirm = false
                if (cleared && reset && cache) onKeyChanged()
                else message = "Alguns dados não puderam ser apagados. Tente novamente."
            } }) { Text("Apagar") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } }
    )
}

@Composable
private fun Section(title: String) {
    Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun Options(options: Map<String, String>, current: String, select: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) -> FilterChip(id == current, { select(id) }, { Text(label) }) }
    }
}

@Composable
private fun Swatches(label: String, current: Long, select: (Long) -> Unit) {
    Text(label)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        palette.forEach { (value, name) ->
            val color = Color(value)
            Box(
                Modifier.size(48.dp).semantics { contentDescription = "$label, $name" }.clickable { select(value) }
                    .padding(5.dp).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).background(color, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (current == value) Icon(Icons.Rounded.Check, "Selecionada", tint = if (color.luminance() > .35f) Color.Black else Color.White)
            }
        }
    }
}

@Composable
private fun Toggle(title: String, value: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { set(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(value, set)
    }
}
