package app.nexavideo.shorts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexavideo.*
import app.nexavideo.core.*
import app.nexavideo.domain.*
import app.nexavideo.player.Playback
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun Shorts() {
    val vm = LocalModel.current
    val prefs = LocalPrefs.current
    val scope = rememberCoroutineScope()
    val data = pages(Query(Source.SHORTS, text = "#shorts", language = prefs.language))
    val pager = rememberPagerState { data.rows.size }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Text("YouTube · até 3 min · seleção por duração, fora do feed oficial de Shorts",
            style = MaterialTheme.typography.labelSmall)
        data.error?.let { Retry(it) { scope.launch { data.fetch() } } }
        if (data.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!data.busy && data.rows.isEmpty() && data.error == null) {
            Text("Nenhum vídeo curto nesta página.")
            if (data.next != null) Button({ scope.launch { data.fetch() } }) { Text("Próxima página") }
        }
        VerticalPager(pager, Modifier.weight(1f), key = { data.rows[it].id }) { index ->
            val video = data.rows[index]
            val active = index == pager.settledPage
            if (active && index >= data.rows.size - 3 && !prefs.saver && !prefs.battery && data.next != null) {
                LaunchedEffect(data.next) { scope.launch { data.fetch() } }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                val player = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 430.dp).aspectRatio(.85f)
                if (active) Playback(video, player) else AsyncImage(video.image, null, player)
                Text(video.title, maxLines = 2, style = MaterialTheme.typography.titleMedium)
                if (active) {
                    VideoActions(video)
                    TextButton({ vm.go(Screen.WATCH, video, "comments") }) { Text("Comentários e detalhes") }
                    if (index == data.rows.lastIndex && data.next != null)
                        TextButton({ scope.launch { data.fetch() } }) { Text("Mais vídeos") }
                }
            }
        }
    }
}
