package app.nexavideo.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.database.Entry
import app.nexavideo.domain.Item
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val tabs = listOf("Tudo", "Histórico", "Favoritos", "Coleções", "Pastas", "Etiquetas", "Anotações", "Metas", "Canais")

internal fun Entry.groups(tab: String) = when (tab) {
    "Coleções" -> collections.labels()
    "Pastas" -> listOfNotNull(folder.takeIf(String::isNotBlank))
    "Etiquetas" -> tags.labels()
    "Canais" -> listOfNotNull(channel.takeIf(String::isNotBlank))
    else -> emptyList()
}

internal fun Entry.matches(tab: String, group: String) = when (tab) {
    "Tudo" -> true
    "Histórico" -> watched > 0
    "Favoritos" -> favorite
    "Anotações" -> note.isNotBlank()
    "Metas" -> goal.isNotBlank()
    else -> groups(tab).let { it.isNotEmpty() && (group.isBlank() || group in it) }
}

@Composable
fun LibraryScreen(library: Library, onOpen: (Item) -> Unit) {
    val entries by library.entries.collectAsStateWithLifecycle(emptyList())
    val error by library.error.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(tabs.first()) }
    var group by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Item?>(null) }
    val groups = remember(entries, tab) { entries.flatMap { it.groups(tab) }.distinct().sorted() }
    val visible = remember(entries, tab, group) {
        entries.filter { it.matches(tab, group.takeIf { it in groups }.orEmpty()) }
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Neste dispositivo", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${entries.count { it.watched > 0 }} vídeos vistos  ·  " +
                    "${entries.count { it.favorite }} favoritos  ·  " +
                    "${entries.count { it.done }}/${entries.count { it.goal.isNotBlank() }} metas concluídas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item { Choices(tabs, tab) { tab = it; group = "" } }
        if (groups.isNotEmpty()) item {
            Choices(groups, group) { group = if (group == it) "" else it }
        }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        if (visible.isEmpty()) item {
            Text("Nenhum vídeo aqui. Abra um vídeo e toque em Salvar para organizar sua biblioteca.")
        }
        items(visible, key = { it.id }) { entry ->
            val video = entry.item()
            Card(onClick = { onOpen(video) }, shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (entry.image.isNotBlank()) AsyncImage(
                        entry.image, null, Modifier.width(86.dp).aspectRatio(1.6f).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        val caption = listOfNotNull(
                            video.channel.takeIf { it.isNotBlank() },
                            if (entry.seconds > 0) "%d:%02d".format(entry.seconds / 60, entry.seconds % 60) else null,
                            if (entry.favorite) "Favorito" else null
                        ).joinToString(" · ")
                        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        if (entry.goal.isNotBlank()) Text(
                            (if (entry.done) "✓ " else "Meta · ") + entry.goal, style = MaterialTheme.typography.bodySmall
                        )
                        if (entry.note.isNotBlank()) Text(entry.note, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { editing = video }) { Icon(Icons.Outlined.Edit, "Editar na biblioteca") }
                }
            }
        }
    }
    editing?.let { Editor(library, it, true) { editing = null } }
}

@Composable
private fun Choices(options: List<String>, selected: String, select: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { select(it) }, { Text(it) }) }
    }
}

@Composable
fun SaveButton(library: Library, video: Item) {
    var open by remember(video.id) { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Icon(Icons.Outlined.BookmarkAdd, null)
        Text("Salvar")
    }
    if (open) Editor(library, video, false) { open = false }
}

@Composable
private fun Editor(library: Library, video: Item, allowDelete: Boolean, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    var model by remember(video.id) { mutableStateOf<Entry?>(null) }
    var confirming by remember { mutableStateOf(false) }
    val error by library.error.collectAsStateWithLifecycle()
    LaunchedEffect(video.id) { model = library.get(video.id) }
    val item = model ?: return
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (confirming) "Remover do dispositivo?" else "Minha biblioteca") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (confirming) {
                    Text("Seu progresso, anotações e metas deste vídeo serão excluídos.")
                } else {
                    Check("Favorito", item.favorite) { model = item.copy(favorite = it) }
                    Field("Pasta", item.folder, 80) { model = item.copy(folder = it) }
                    Field("Coleções (separe por vírgulas)", item.collections, 2000) { model = item.copy(collections = it) }
                    Field("Etiquetas (separe por vírgulas)", item.tags, 300) { model = item.copy(tags = it) }
                    Field("Meta de estudo", item.goal, 300) { model = item.copy(goal = it) }
                    if (item.goal.isNotBlank()) Check("Concluída", item.done) { model = item.copy(done = it) }
                    Field("Anotações", item.note, 10000, true) { model = item.copy(note = it) }
                    if (allowDelete) TextButton(onClick = { confirming = true }) {
                        Text("Remover da biblioteca", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                scope.launch {
                    val ok = if (confirming) library.delete(video.id) else library.edit(video) {
                        it.copy(
                            favorite = item.favorite, folder = item.folder.trim(),
                            collections = item.collections.labels().joinToString(", "),
                            tags = item.tags.labels().joinToString(", "), note = item.note.trim(),
                            goal = item.goal.trim(), done = item.done && item.goal.isNotBlank()
                        )
                    }
                    if (ok) close()
                }
            }) { Text(if (confirming) "Remover" else "Salvar") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } }
    )
}

@Composable
private fun Field(label: String, value: String, max: Int, multi: Boolean = false, update: (String) -> Unit) {
    OutlinedTextField(value, { update(it.take(max)) }, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = !multi, maxLines = if (multi) 7 else 1)
}

@Composable
private fun Check(label: String, value: Boolean, update: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { update(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(value, update)
        Text(label)
    }
}
