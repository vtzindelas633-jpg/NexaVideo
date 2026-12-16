package app.nexavideo.network

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.io.IOException
import java.io.InterruptedIOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

// Only internal, constant relative paths are passed to @Url. Never log request headers.
internal interface Service {
    @GET
    suspend fun read(
        @Url endpoint: String, @HeaderMap headers: Map<String, String>,
        @QueryMap params: Map<String, String>
    ): Response<JsonObject>

    @POST
    suspend fun post(
        @Url endpoint: String, @HeaderMap headers: Map<String, String>,
        @QueryMap params: Map<String, String>, @Body body: JsonObject
    ): Response<JsonObject>

    @PUT("playlists")
    suspend fun updatePlaylist(
        @HeaderMap headers: Map<String, String>, @Query("part") part: String, @Body body: JsonObject
    ): Response<JsonObject>

    @DELETE("subscriptions")
    suspend fun unsubscribe(
        @HeaderMap headers: Map<String, String>, @Query("id") id: String
    ): Response<JsonObject>

    @POST("videos/rate")
    suspend fun rate(
        @HeaderMap headers: Map<String, String>, @Query("id") id: String, @Query("rating") rating: String
    ): Response<JsonObject>
}

internal fun service(base: String = "https://www.googleapis.com/youtube/v3/"): Service =
    Retrofit.Builder().baseUrl(base)
        .client(OkHttpClient.Builder()
            .callTimeout(25, TimeUnit.SECONDS)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .retryOnConnectionFailure(false) // Never implicitly duplicate a comment or subscription.
            .build())
        .addConverterFactory(GsonConverterFactory.create())
        .build().create(Service::class.java)

@Suppress("DEPRECATION")
internal fun androidHeaders(context: Context): Map<String, String> {
    val name = context.packageName
    val signature = if (Build.VERSION.SDK_INT >= 28)
        context.packageManager.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES)
            .signingInfo?.apkContentsSigners?.firstOrNull()
    else context.packageManager.getPackageInfo(name, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()
    val sha = signature?.let { MessageDigest.getInstance("SHA-1").digest(it.toByteArray()) }
        ?.joinToString("") { "%02X".format(it) }.orEmpty()
    return mapOf("X-Android-Package" to name, "X-Android-Cert" to sha)
}

internal class MissingResource : IOException("Conteúdo privado, removido ou indisponível.")

internal fun apiFailure(response: Response<*>): IOException {
    val reason = runCatching {
        val error = JsonParser.parseString(response.errorBody()?.string()).asJsonObject.getAsJsonObject("error")
        error.getAsJsonArray("errors")?.firstOrNull()?.asJsonObject?.get("reason")?.asString
            ?: error.get("status")?.asString
    }.getOrNull()
    if (response.code() == 404) return MissingResource()
    return IOException(when {
        response.code() == 401 -> "Autorização expirada. Autorize sua conta novamente."
        response.code() == 429 || reason in setOf("quotaExceeded", "dailyLimitExceeded",
            "rateLimitExceeded", "userRateLimitExceeded", "RESOURCE_EXHAUSTED") ->
            "Limite da API do YouTube atingido. Tente mais tarde."
        reason == "commentsDisabled" -> "Os comentários estão desativados para este vídeo."
        reason == "subscriptionDuplicate" -> "Você já está inscrito neste canal."
        reason == "insufficientPermissions" -> "Autorize esta ação na tela da conta."
        reason == "youtubeSignupRequired" -> "Crie um canal no YouTube antes de realizar esta ação."
        reason in setOf("keyInvalid", "accessNotConfigured", "ipRefererBlocked", "API_KEY_INVALID") ->
            "Confira a chave, a ativação da YouTube Data API e as restrições de aplicativo."
        response.code() == 403 -> "Acesso negado. Verifique as permissões e a configuração da API."
        response.code() >= 500 -> "O YouTube está indisponível. Tente novamente mais tarde."
        else -> "Pedido recusado pelo YouTube (${response.code()}). Confira os dados."
    })
}

internal suspend fun request(block: suspend () -> Response<JsonObject>): Response<JsonObject> =
    try {
        block()
    } catch (_: InterruptedIOException) {
        throw IOException("A conexão demorou demais. Tente novamente.")
    } catch (_: IOException) {
        throw IOException("Não foi possível conectar ao YouTube. Verifique a internet.")
    } catch (_: com.google.gson.JsonParseException) {
        throw IOException("O YouTube enviou uma resposta inválida.")
    }
