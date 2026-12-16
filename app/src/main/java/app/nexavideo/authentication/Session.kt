package app.nexavideo.authentication

import android.accounts.Account as GoogleAccount
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

internal const val READ = "https://www.googleapis.com/auth/youtube.readonly"
internal const val WRITE = "https://www.googleapis.com/auth/youtube.force-ssl"

data class Profile(
    val email: String? = null,
    val name: String? = null,
    val photo: String? = null,
    val canRead: Boolean = false,
    val canWrite: Boolean = false,
    val expired: Boolean = false
) {
    internal fun authorized(granted: List<String>, requestedWrite: Boolean): Profile {
        val required = if (requestedWrite) WRITE else READ
        require(required in granted)
        return copy(canRead = true, canWrite = requestedWrite, expired = false)
    }
}

/**
 * A local account selector. There is no server session. Only Google's OAuth access
 * token authenticates YouTube requests. Neither token enters UI state or storage.
 */
@Singleton
class Session @Inject constructor(@ApplicationContext private val context: Context) {
    private val profile = MutableStateFlow(Profile())
    val state = profile.asStateFlow()
    private val credentials by lazy { CredentialManager.create(context) }
    private var bearer: String? = null

    @Synchronized fun token(): String? = bearer

    fun invalidate() = token()?.let(::invalidate) ?: Unit

    @Synchronized
    fun invalidate(rejected: String) {
        if (bearer != rejected) return
        bearer = null
        profile.value = profile.value.copy(canRead = false, canWrite = false, expired = true)
        // Attempt eviction even if Google Play services is temporarily unavailable.
        runCatching {
            Identity.getAuthorizationClient(context)
                .clearToken(ClearTokenRequest.builder().setToken(rejected).build())
        }
    }

    internal suspend fun signIn(activity: Activity, clientId: String) {
        if (state.value.email != null) signOut()
        val option = GetSignInWithGoogleOption.Builder(clientId).build()
        val result = credentials.getCredential(
            activity, GetCredentialRequest.Builder().addCredentialOption(option).build()
        ).credential
        require(result is CustomCredential && result.type in setOf(
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
        ))
        val account = GoogleIdTokenCredential.createFrom(result.data)
        profile.value = Profile(account.id, account.displayName, account.profilePictureUri?.toString())
    }

    internal suspend fun authorize(
        email: String,
        write: Boolean,
        launch: (IntentSenderRequest) -> Unit
    ) {
        val request = AuthorizationRequest.builder()
            .setAccount(GoogleAccount(email, "com.google"))
            .setRequestedScopes(listOf(Scope(if (write) WRITE else READ)))
            .build()
        val result = Identity.getAuthorizationClient(context).authorize(request).await()
        check(profile.value.email == email)
        if (result.hasResolution()) {
            launch(IntentSenderRequest.Builder(checkNotNull(result.pendingIntent)).build())
        } else {
            accept(email, write, result)
        }
    }

    internal fun finishAuthorization(email: String, write: Boolean, data: Intent?) {
        accept(email, write, Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data))
    }

    @Synchronized
    private fun accept(email: String, write: Boolean, result: AuthorizationResult) {
        check(profile.value.email == email)
        val next = profile.value.authorized(result.grantedScopes, write)
        bearer = checkNotNull(result.accessToken).also { require(it.isNotBlank()) }
        profile.value = next
    }

    internal suspend fun revoke() {
        val user = state.value
        val request = RevokeAccessRequest.builder()
            .setAccount(GoogleAccount(checkNotNull(user.email), "com.google"))
            .setScopes(listOf(Scope(if (user.canWrite) WRITE else READ)))
            .build()
        Identity.getAuthorizationClient(context).revokeAccess(request).await()
        signOut()
    }

    suspend fun signOut() {
        synchronized(this) {
            bearer = null
            profile.value = Profile()
        }
        credentials.clearCredentialState(ClearCredentialStateRequest())
    }
}
