package app.nexavideo.authentication

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nexavideo.BuildConfig
import app.nexavideo.R
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val DOCS = "https://github.com/vtzindelas633-jpg/NexaVideo/blob/main/"

@Composable
fun Account(session: Session) {
    val profile by session.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current ?: return
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var write by rememberSaveable { mutableStateOf(false) }
    var clientId by rememberSaveable { mutableStateOf(BuildConfig.WEB_CLIENT_ID) }
    val enabled = !busy && pending == null
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        val email = pending
        pending = null
        message = when {
            it.resultCode != Activity.RESULT_OK || email == null -> "Autorização cancelada."
            else -> runCatching {
                session.finishAuthorization(email, write, it.data)
                "Acesso autorizado."
            }.getOrDefault("Acesso não concedido. Confira a conta e as permissões.")
        }
    }

    fun runAction(action: suspend () -> Unit) {
        if (busy || pending != null) return
        busy = true
        message = null
        scope.launch {
            try {
                withTimeout(120_000) { action() }
            } catch (_: TimeoutCancellationException) {
                message = "Tempo esgotado. Confira a rede e tente novamente."
            } catch (e: CancellationException) {
                throw e
            } catch (_: GetCredentialCancellationException) {
                message = "Login cancelado."
            } catch (_: NoCredentialException) {
                message = "Adicione uma conta Google ao dispositivo e tente novamente."
            } catch (_: Exception) {
                pending = null
                message = "Não foi possível concluir. Confira a rede, o Google Play Services e a configuração OAuth."
            } finally {
                busy = false
            }
        }
    }

    fun authorize(email: String, editing: Boolean) = runAction {
        session.authorize(email, editing) {
            pending = email
            write = editing
            launcher.launch(it)
        }
    }

    fun open(link: String) {
        runCatching { uri.openUri(link) }.onFailure { message = "Sem navegador disponível." }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val email = profile.email
        if (email == null) {
            Text("Conta Google", style = MaterialTheme.typography.titleLarge)
            Text("O login é opcional. Conecte seu perfil e depois escolha o acesso ao YouTube.")
            if (BuildConfig.WEB_CLIENT_ID.isBlank()) {
                Text("Use o ID público do cliente Web do seu projeto Google Cloud. Não informe um segredo.")
                OutlinedTextField(clientId, { clientId = it.trim().take(256) },
                    label = { Text("ID do cliente Web") }, singleLine = true)
                TextButton(onClick = { open(DOCS + "README.md") }) { Text("Ver configuração") }
            }
            if (clientId.matches(Regex("[a-zA-Z0-9_-]+[.]apps[.]googleusercontent[.]com"))) {
                Button(
                    onClick = { runAction { session.signIn(activity, clientId) } },
                    enabled = enabled,
                    contentPadding = PaddingValues(start = 2.dp, end = 16.dp),
                    colors = ButtonDefaults.buttonColors(Color(0xfff2f2f2), Color(0xff1f1f1f))
                ) {
                    Image(painterResource(R.drawable.google_sign_in), null, Modifier.size(40.dp))
                    Text("Entrar com o Google")
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                profile.photo?.let {
                    AsyncImage(
                        ImageRequest.Builder(LocalContext.current).data(it)
                            .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build(),
                        null, Modifier.size(48.dp).clip(CircleShape)
                    )
                }
                Column {
                    Text(profile.name ?: "Conta Google", style = MaterialTheme.typography.titleMedium)
                    Text(email, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (profile.expired) Text("O acesso ao YouTube expirou. Autorize novamente.")
            if (!profile.canRead) {
                Text("Consulte suas inscrições, playlists e curtidas.")
                Button(onClick = { authorize(email, false) }, enabled = enabled) { Text("Autorizar leitura") }
            } else {
                Text("Leitura do YouTube autorizada")
            }
            if (!profile.canWrite) {
                Text("Para curtir, comentar e gerenciar inscrições e playlists, permita alterações na sua conta.")
                OutlinedButton(onClick = { authorize(email, true) }, enabled = enabled) { Text("Autorizar alterações") }
            } else {
                Text("Alterações autorizadas")
            }
            Text("A biblioteca local é compartilhada neste aparelho, mesmo após sair.", style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton(onClick = { runAction { session.signIn(activity, clientId) } }, enabled = enabled) { Text("Trocar conta") }
                TextButton(onClick = { runAction { session.signOut() } }, enabled = enabled) { Text("Sair") }
            }
            TextButton(onClick = { confirm = true }, enabled = enabled) {
                Text("Revogar acesso", color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = { open("https://myaccount.google.com/connections") }) { Text("Permissões no Google") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (pending != null) TextButton(onClick = { pending = null }) { Text("Cancelar autorização pendente") }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Row {
            TextButton(onClick = { open(DOCS + "PRIVACIDADE.md") }) { Text("Privacidade") }
            TextButton(onClick = { open(DOCS + "TERMOS.md") }) { Text("Termos de uso") }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Revogar todas as permissões?") },
        text = { Text("Isso desconecta o NexaVideo desta conta Google. Os dados locais e as alterações já feitas no YouTube permanecem.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                runAction { session.revoke() }
            }) { Text("Revogar") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } }
    )
}
