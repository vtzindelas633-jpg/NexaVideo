package app.nexavideo.profile

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.*
import app.nexavideo.authentication.Account
import app.nexavideo.core.*
import app.nexavideo.domain.*

@Composable
fun Profile() {
    val vm = LocalModel.current
    val account by vm.session.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    val sources = listOf(Source.SUBSCRIPTIONS, Source.LIKED, Source.MY_PLAYLISTS)
    val q = if (account.canRead) Query(sources[selected]) else null
    Feed(q) {
        Account(vm.session)
        if (account.canRead) {
            Heading("No YouTube")
            Chips(listOf("Inscrições", "Curtidos", "Playlists"), selected) { selected = it }
            if (selected == 2 && account.canWrite) {
                Button({ creating = true }) { Text("Criar playlist privada") }
            }
        }
    }
    if (creating) EditDialog("Nova playlist", "", 150, { creating = false }) {
        vm.catalog.createPlaylist(it)
        vm.revision++
    }
}
