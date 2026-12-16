package app.nexavideo.ai

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal fun endpoint(value: String) = value.trim().toHttpUrlOrNull()?.takeIf {
    it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null
}

private val client by lazy {
    OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()
}

internal suspend fun gemini(url: HttpUrl, token: String, prompt: String): String {
    val body = JsonObject().apply { addProperty("prompt", prompt.take(10000)) }
    val request = Request.Builder().url(url).header("Authorization", "Bearer $token")
        .post(body.toString().toRequestBody("application/json".toMediaType())).build()
    return suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        check(it.isSuccessful)
                        val source = requireNotNull(it.body).source()
                        check(!source.request(65537))
                        JsonParser.parseString(source.readUtf8()).asJsonObject.get("text").asString
                            .take(8000).also { answer -> check(answer.isNotBlank()) }
                    }
                }
                result.fold({ continuation.resume(it) }, { continuation.resumeWithException(it) })
            }
        })
    }
}
