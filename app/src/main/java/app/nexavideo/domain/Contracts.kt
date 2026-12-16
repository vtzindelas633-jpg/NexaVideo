package app.nexavideo.domain

enum class Kind { VIDEO, CHANNEL, PLAYLIST, COMMENT, CATEGORY }

data class Item(
    val id: String,
    val title: String,
    val kind: Kind = Kind.VIDEO,
    val image: String = "",
    val channel: String = "",
    val channelId: String = "",
    val description: String = "",
    val published: String = "",
    val duration: String = "",
    val views: String = "",
    val live: Boolean = false,
    val banner: String = "",
    val subscribers: String = "",
    val subscriptionId: String = ""
)

enum class Source {
    POPULAR, SEARCH, LIVE, SHORTS, SUBSCRIPTIONS, SUBSCRIPTION_VIDEOS, LIKED, MY_PLAYLISTS,
    CHANNEL, CHANNEL_PLAYLISTS, PLAYLIST, COMMENTS, CATEGORIES, VIDEO
}

data class Query(
    val source: Source,
    val text: String = "",
    val id: String = "",
    val kind: Kind = Kind.VIDEO,
    val category: String = "",
    val order: String = "relevance",
    val duration: String = "",
    val after: String = "",
    val language: String = "pt"
) : java.io.Serializable

data class Page(val items: List<Item>, val next: String? = null)

interface Catalog {
    fun clearCache() {}
    suspend fun load(query: Query, page: String? = null): Page
    suspend fun rate(video: String, like: Boolean)
    suspend fun liked(video: String): Boolean
    suspend fun subscription(channel: String): String?
    suspend fun subscribe(channel: String): String
    suspend fun unsubscribe(subscriptionId: String)
    suspend fun createPlaylist(title: String): String
    suspend fun renamePlaylist(id: String, title: String)
    suspend fun add(playlist: String, video: String)
    suspend fun comment(video: String, text: String)
}
