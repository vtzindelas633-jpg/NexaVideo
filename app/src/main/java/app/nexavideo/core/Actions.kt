package app.nexavideo.core

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.*
import app.nexavideo.domain.*
import app.nexavideo.library.SaveButton
import kotlinx.coroutines.*

fun Context.shareUrl(url: String) {
    try {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        startActivity(Intent.createChooser(send, "Compartilhar"))
    } catch (_: Exception) {
        Toast.makeText(this, "Nenhum aplicativo para compartilhar.", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun Mutation(label: String, enabled: Boolean = true, action: suspend () -> Unit) {
    val vm = LocalModel.current
    val access by vm.session.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    TextButton({
        if (!access.canWrite) vm.go(Screen.PROFILE)
        else if (!busy) scope.launch {
            busy = true
            val message = try {
                withTimeout(30000) { action() }
                vm.catalog.clearCache()
                "YouTube atualizado."
            } catch (e: Exception) { failure(e) }
            finally { busy = false }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }, enabled = enabled && !busy) { Text(if (busy) "Enviando…" else label) }
}

@Composable
fun EditDialog(title: String, initial: String, max: Int, dismiss: () -> Unit, save: suspend (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) },
        text = { OutlinedTextField(value, { value = it.take(max) }, maxLines = 5) },
        confirmButton = {
            Mutation("Enviar ao YouTube", value.isNotBlank() && value.length <= max) {
                save(value.trim())
                dismiss()
            }
        }, dismissButton = { TextButton(dismiss) { Text("Cancelar") } })
}

@Composable
fun Subscribe(channel: String) {
    if (channel.isBlank()) return
    val vm = LocalModel.current
    val access by vm.session.state.collectAsStateWithLifecycle()
    var subscription by remember(channel) { mutableStateOf<String?>(null) }
    var loaded by remember(channel) { mutableStateOf(false) }
    var error by remember(channel) { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(channel, access.canRead, attempt) {
        if (access.canRead) try {
            subscription = vm.catalog.subscription(channel)
            loaded = true
            error = null
        } catch (e: Exception) { error = failure(e) }
    }
    if (error != null) TextButton({ attempt++ }) { Text("Rever inscrição") }
    else Mutation(if (subscription == null) "Inscrever-se" else "Cancelar inscrição", loaded || !access.canRead) {
        val current = subscription
        if (current == null) subscription = vm.catalog.subscribe(channel)
        else {
            vm.catalog.unsubscribe(current)
            subscription = null
        }
    }
}

@Composable
fun VideoActions(video: Item) {
    val vm = LocalModel.current
    val context = LocalContext.current
    val access by vm.session.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var liked by remember(video.id) { mutableStateOf<Boolean?>(null) }
    var adding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(video.id, access.canRead, attempt) {
        if (access.canRead) try {
            liked = vm.catalog.liked(video.id)
            error = null
        } catch (e: Exception) { error = failure(e) }
    }
    Row {
        if (video.channelId.isNotEmpty()) {
            TextButton({ vm.open(Item(video.channelId, video.channel, Kind.CHANNEL)) }, Modifier.weight(1f)) {
                Text(video.channel.ifBlank { "Canal" }, maxLines = 2)
            }
            Subscribe(video.channelId)
        }
    }
    Row {
        if (error != null) TextButton({ attempt++ }) { Text("Rever curtida") }
        else Mutation(if (liked == true) "Descurtir" else "Curtir", liked != null || !access.canRead) {
            val value = liked != true
            vm.catalog.rate(video.id, value)
            liked = value
        }
        TextButton({ context.shareUrl("https://youtu.be/${video.id}") }) { Text("Compartilhar") }
        TextButton({ if (access.canWrite) adding = true else vm.go(Screen.PROFILE) }) { Text("+ Playlist") }
    }
    SaveButton(vm.library, video)
    if (adding) {
        val playlists = pages(Query(Source.MY_PLAYLISTS))
        AlertDialog(onDismissRequest = { adding = false }, title = { Text("Adicionar à playlist") },
            text = {
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(playlists.rows) { list ->
                        Mutation(list.title) { vm.catalog.add(list.id, video.id); adding = false }
                    }
                    item {
                        if (playlists.busy) LinearProgressIndicator()
                        else if (playlists.error != null || playlists.next != null) {
                            TextButton({ scope.launch { playlists.fetch() } }) { Text("Carregar playlists") }
                        } else if (playlists.rows.isEmpty()) Text("Crie uma playlist em Sua conta.")
                    }
                }
            }, confirmButton = { TextButton({ adding = false }) { Text("Fechar") } })
    }
}
