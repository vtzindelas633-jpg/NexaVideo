package app.nexavideo.network

import android.content.Context
import app.nexavideo.BuildConfig
import app.nexavideo.authentication.Session
import app.nexavideo.domain.*
import app.nexavideo.settings.Settings
import com.google.gson.JsonObject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTube internal constructor(
    transport: () -> Service,
    private val apiKey: suspend () -> String,
    private val identity: () -> Map<String, String>,
    private val token: () -> String?,
    private val invalidate: (String) -> Unit,
    private val saver: () -> Boolean = { false }
) : Catalog {
    @Inject constructor(
        @ApplicationContext context: Context,
        session: Session,
        settings: Settings
    ) : this(
        { service() },
        { settings.apiKey() ?: BuildConfig.YOUTUBE_API_KEY },
        { androidHeaders(context) },
        session::token,
        session::invalidate,
        { settings.prefs.value.saver }
    )

    private val api by lazy(transport)
    private val android by lazy(identity)
    private val requests = Semaphore(3)
    private val cache = LinkedHashMap<Triple<Query, String?, Boolean>, Pair<Long, Page>>(24, .75f, true)
    private var generation = 0L

    @Synchronized
    override fun clearCache() {
        generation++
        cache.clear()
    }

    private suspend fun <T> execute(
        privateOnly: Boolean = true,
        block: suspend (Map<String, String>) -> T
    ): T {
        // Capture before queuing so a pending edit cannot be sent from a different account.
        val bearer = token()
        if (privateOnly && bearer == null) throw IOException("Autorize o YouTube na tela da conta.")
        return withContext(Dispatchers.IO) {
            requests.withPermit {
                val headers = if (bearer == null) {
                    val key = apiKey().trim()
                    if (key.isEmpty()) throw IOException("Adicione a chave do YouTube nas preferências ou autorize a conta.")
                    android + ("X-Goog-Api-Key" to key)
                } else mapOf("Authorization" to "Bearer $bearer")
                block(headers)
            }
        }
    }

    private suspend fun send(
        headers: Map<String, String>,
        action: suspend () -> Response<JsonObject>
    ): JsonObject {
        val bearer = headers["Authorization"]?.removePrefix("Bearer ")
        fun checkSession() {
            if (bearer != null && token() != bearer) throw IOException("A conta mudou. Tente novamente.")
        }
        checkSession()
        val response = request(action)
        if (!response.isSuccessful) {
            if (response.code() == 401 && bearer != null) invalidate(bearer)
            throw apiFailure(response)
        }
        checkSession()
        return response.body() ?: JsonObject()
    }

    override suspend fun load(query: Query, page: String?): Page {
        val personal = query.source in setOf(Source.LIKED, Source.SUBSCRIPTIONS, Source.SUBSCRIPTION_VIDEOS, Source.MY_PLAYLISTS)
        return execute(personal) { headers ->
            val reduced = saver()
            val key = Triple(query, page, reduced)
            val public = "Authorization" !in headers
            val revision = synchronized(this) {
                val entry = cache[key]
                if (public && entry != null && System.nanoTime() - entry.first < 180_000_000_000L)
                    return@execute entry.second
                generation
            }
            val endpoint = query.endpoint(page)
            val result = send(headers) { api.read(endpoint.path, headers, endpoint.params) }
            var items = result.rows().mapNotNull { it.item(query.source, endpoint.kind, reduced) }
            // search.list and playlistItems.list do not include duration or statistics.
            // Enrich a complete page in one call, keeping the original order.
            val subscriptions = query.source == Source.SUBSCRIPTION_VIDEOS
            if (subscriptions && items.isNotEmpty()) items = uploads(headers, items)
            if (items.isNotEmpty() && (subscriptions ||
                    (endpoint.kind == Kind.VIDEO && endpoint.path in setOf("search", "playlistItems")))) {
                val ids = items.map { it.id }.distinct().joinToString(",")
                val details = Query(Source.VIDEO, id = ids).endpoint(null)
                val videos = send(headers) { api.read(details.path, headers, details.params) }
                    .rows().mapNotNull { it.item(Source.VIDEO, Kind.VIDEO, reduced) }.associateBy { it.id }
                items = items.mapNotNull { videos[it.id] }
            }
            if (subscriptions) items = items.sortedByDescending { it.published }
            if (query.source == Source.SHORTS) {
                items = items.filter {
                    !it.live && runCatching { Duration.parse(it.duration).seconds in 1..180 }.getOrDefault(false)
                }
            }
            val loaded = Page(items, result.next()?.takeUnless { it == page })
            if (public) synchronized(this) {
                if (revision == generation) {
                    cache[key] = System.nanoTime() to loaded
                    if (cache.size > 24) cache.remove(cache.keys.first())
                }
            }
            loaded
        }
    }

    // A limited sample per group of five subscriptions. Never infer an official home feed.
    private suspend fun uploads(headers: Map<String, String>, channels: List<Item>): List<Item> {
        val params = mapOf("part" to "contentDetails", "id" to channels.joinToString(",") { it.id })
        val playlists = send(headers) { api.read("channels", headers, params) }.rows().mapNotNull {
            it.obj("contentDetails").obj("relatedPlaylists").str("uploads").ifBlank { null }
        }.distinct().take(5)
        return coroutineScope {
            val parallel = Semaphore(2)
            playlists.map { playlist ->
                async {
                    parallel.withPermit {
                        val page = mapOf("part" to "snippet", "maxResults" to "2", "playlistId" to playlist)
                        try {
                            send(headers) { api.read("playlistItems", headers, page) }.rows()
                                .mapNotNull { it.item(Source.PLAYLIST, Kind.VIDEO) }
                        } catch (_: MissingResource) {
                            // A channel with no public uploads can lack a readable upload playlist.
                            emptyList()
                        }
                    }
                }
            }.awaitAll().flatten()
        }
    }

    private suspend fun <T> mutate(action: suspend (Map<String, String>) -> T) =
        execute(block = action).also { clearCache() }

    override suspend fun rate(video: String, like: Boolean) {
        mutate { h -> send(h) { api.rate(h, video, if (like) "like" else "none") } }
    }

    override suspend fun liked(video: String): Boolean = execute { h ->
        send(h) { api.read("videos/getRating", h, mapOf("id" to video)) }
            .rows().firstOrNull()?.str("rating") == "like"
    }

    override suspend fun subscription(channel: String): String? = execute { h ->
        val params = mapOf("part" to "id", "mine" to "true", "forChannelId" to channel)
        send(h) { api.read("subscriptions", h, params) }.rows().firstOrNull()?.requireId()
    }

    private suspend fun insert(path: String, snippet: JsonObject, privatePlaylist: Boolean = false) =
        mutate { h ->
            val body = JsonObject().apply {
                add("snippet", snippet)
                if (privatePlaylist) add("status", JsonObject().apply { addProperty("privacyStatus", "private") })
            }
            val part = if (privatePlaylist) "snippet,status" else "snippet"
            send(h) { api.post(path, h, mapOf("part" to part), body) }.requireId()
        }

    override suspend fun subscribe(channel: String) = insert("subscriptions", JsonObject().apply {
        add("resourceId", JsonObject().apply {
            addProperty("kind", "youtube#channel")
            addProperty("channelId", channel)
        })
    })

    override suspend fun unsubscribe(subscriptionId: String) {
        mutate { h -> send(h) { api.unsubscribe(h, subscriptionId) } }
    }

    private fun validTitle(title: String): String {
        if (title.trim().length !in 1..150) throw IOException("Use de 1 a 150 caracteres no título.")
        return title.trim()
    }

    override suspend fun createPlaylist(title: String) = insert("playlists", JsonObject().apply {
        addProperty("title", validTitle(title))
    }, privatePlaylist = true)

    override suspend fun renamePlaylist(id: String, title: String) {
        val name = validTitle(title)
        mutate { h ->
            // playlists.update clears omitted descriptions, languages and translations.
            val params = mapOf("part" to "snippet,localizations", "id" to id)
            val original = send(h) { api.read("playlists", h, params) }.rows().singleOrNull()
                ?: throw IOException("Playlist indisponível.")
            val snippet = original.obj("snippet")
            if (snippet.str("title").isBlank()) throw IOException("Não foi possível ler a playlist.")
            val localized = original.obj("localizations")
            val body = JsonObject().apply {
                addProperty("id", id)
                add("snippet", JsonObject().apply {
                    addProperty("title", name)
                    addProperty("description", snippet.str("description"))
                    snippet.get("defaultLanguage")?.let { add("defaultLanguage", it) }
                })
                if (localized.size() > 0) add("localizations", localized)
            }
            val part = if (localized.size() > 0) "snippet,localizations" else "snippet"
            send(h) { api.updatePlaylist(h, part, body) }
        }
    }

    override suspend fun add(playlist: String, video: String) {
        insert("playlistItems", JsonObject().apply {
            addProperty("playlistId", playlist)
            add("resourceId", JsonObject().apply {
                addProperty("kind", "youtube#video")
                addProperty("videoId", video)
            })
        })
    }

    override suspend fun comment(video: String, text: String) {
        if (text.trim().length !in 1..10_000) throw IOException("Use de 1 a 10.000 caracteres no comentário.")
        insert("commentThreads", JsonObject().apply {
            addProperty("videoId", video)
            add("topLevelComment", JsonObject().apply {
                add("snippet", JsonObject().apply { addProperty("textOriginal", text.trim()) })
            })
        })
    }
}
