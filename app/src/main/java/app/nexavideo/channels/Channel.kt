package app.nexavideo.channels

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.nexavideo.*
import app.nexavideo.core.*
import app.nexavideo.domain.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun Channel(initial: Item) {
    val context = LocalContext.current
    val prefs = LocalPrefs.current
    val scope = rememberCoroutineScope()
    val details = pages(Query(Source.CHANNEL, id = initial.id))
    val channel = details.rows.firstOrNull() ?: initial
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val query = if (tab == 0) Query(Source.SEARCH, id = channel.id, order = "date", language = prefs.language)
        else Query(Source.CHANNEL_PLAYLISTS, id = channel.id)
    Feed(query) {
        if (!prefs.saver && channel.banner.isNotEmpty()) AsyncImage(channel.banner, null,
            Modifier.fillMaxWidth().height(110.dp), contentScale = ContentScale.Crop)
        Row(Modifier.padding(vertical = 12.dp)) {
            AsyncImage(channel.image, null, Modifier.size(64.dp).clip(CircleShape))
            Column(Modifier.padding(start = 12.dp)) {
                Text(channel.title, style = MaterialTheme.typography.titleLarge)
                if (channel.subscribers.isNotEmpty()) Text("${channel.subscribers} inscritos")
            }
        }
        details.error?.let { Retry(it) { scope.launch { details.fetch(true) } } }
        Row {
            Subscribe(channel.id)
            TextButton({ context.shareUrl("https://www.youtube.com/channel/${channel.id}") }) { Text("Compartilhar") }
        }
        if (channel.description.isNotBlank()) {
            Text(channel.description, maxLines = if (expanded) Int.MAX_VALUE else 3)
            TextButton({ expanded = !expanded }) { Text(if (expanded) "Recolher" else "Mais sobre o canal") }
        }
        Chips(listOf("Vídeos", "Playlists"), tab) { tab = it }
    }
}
