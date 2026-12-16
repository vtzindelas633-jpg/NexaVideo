package app.nexavideo.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Prefs(
    val theme: String = "AMOLED",
    val primary: Long = 0xFF4285FFL,
    val secondary: Long = 0xFFAB7BFFL,
    val compact: Boolean = false,
    val grid: Boolean = false,
    val interests: String = "",
    val categories: String = "",
    val motion: Float = 1f,
    val order: String = "relevance",
    val language: String = "pt",
    val saver: Boolean = false,
    val battery: Boolean = false,
    val reduced: Boolean = false
)

private val Context.settingsStore by preferencesDataStore(name = "preferences")
private val keyField = stringPreferencesKey("protected_api_key")
private const val ALIAS = "nexavideo.youtube.v1"
private const val ANDROID = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

internal fun Preferences.decode(): Prefs {
    val base = Prefs()
    return Prefs(
        this[stringPreferencesKey("theme")] ?: base.theme,
        this[longPreferencesKey("primary")] ?: base.primary,
        this[longPreferencesKey("secondary")] ?: base.secondary,
        this[booleanPreferencesKey("compact")] ?: base.compact,
        this[booleanPreferencesKey("grid")] ?: base.grid,
        this[stringPreferencesKey("interests")].orEmpty(),
        this[stringPreferencesKey("categories")].orEmpty(),
        this[floatPreferencesKey("motion")] ?: base.motion,
        this[stringPreferencesKey("order")] ?: base.order,
        this[stringPreferencesKey("language")] ?: base.language,
        this[booleanPreferencesKey("saver")] ?: base.saver,
        this[booleanPreferencesKey("battery")] ?: base.battery,
        this[booleanPreferencesKey("reduced")] ?: base.reduced
    )
}

internal fun MutablePreferences.encode(p: Prefs) {
    this[stringPreferencesKey("theme")] = p.theme
    this[longPreferencesKey("primary")] = p.primary
    this[longPreferencesKey("secondary")] = p.secondary
    this[booleanPreferencesKey("compact")] = p.compact
    this[booleanPreferencesKey("grid")] = p.grid
    this[stringPreferencesKey("interests")] = p.interests.trim().take(300)
    this[stringPreferencesKey("categories")] = p.categories
    this[floatPreferencesKey("motion")] = p.motion.coerceIn(0f, 1f)
    this[stringPreferencesKey("order")] = p.order
    this[stringPreferencesKey("language")] = p.language
    this[booleanPreferencesKey("saver")] = p.saver
    this[booleanPreferencesKey("battery")] = p.battery
    this[booleanPreferencesKey("reduced")] = p.reduced
}

@Singleton
class Settings @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.settingsStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val problem = MutableStateFlow<String?>(null)
    val error = problem.asStateFlow()
    private val data = store.data.catch {
        problem.value = "Não foi possível ler as preferências."
        emit(emptyPreferences())
    }
    val prefs = data.map { it.decode() }.stateIn(scope, SharingStarted.Eagerly, Prefs())
    internal val customKey = data.map { it[keyField] != null }

    private suspend fun <T> protect(fallback: T, block: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            problem.value = "Falha ao acessar preferências ou chave. Confira o armazenamento e cadastre a chave novamente."
            fallback
        }
    }

    internal suspend fun update(change: (Prefs) -> Prefs) = protect(false) {
        store.edit { it.encode(change(it.decode())) }
        problem.value = null
        true
    }

    private fun secret(): SecretKey {
        val vault = KeyStore.getInstance(ANDROID).apply { load(null) }
        (vault.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID)
            .apply { init(spec) }.generateKey()
    }

    suspend fun apiKey(): String? = protect(null as String?) {
        mutex.withLock {
            val stored = store.data.first()[keyField] ?: return@withLock null
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes, 0, 12))
            cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()
        }
    }

    internal suspend fun setKey(key: String) = protect(false) {
        mutex.withLock {
            if (key.isBlank()) {
                store.edit { it.remove(keyField) }
                KeyStore.getInstance(ANDROID).apply { load(null); deleteEntry(ALIAS) }
            } else {
                require(key.matches(Regex("[A-Za-z0-9_-]{20,128}")))
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secret())
                check(cipher.iv.size == 12)
                val bytes = cipher.iv + cipher.doFinal(key.encodeToByteArray())
                store.edit { it[keyField] = Base64.encodeToString(bytes, Base64.NO_WRAP) }
            }
        }
        problem.value = null
        true
    }

    internal suspend fun clear() = protect(false) {
        if (!setKey("")) return@protect false
        store.edit { it.clear() }
        true
    }
}
