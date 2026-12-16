package app.nexavideo.network

import app.nexavideo.domain.*
import com.google.gson.JsonObject
import java.io.IOException

internal fun JsonObject.obj(name: String) = get(name)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
internal fun JsonObject.str(name: String) = get(name)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
internal fun JsonObject.rows() = get("items")?.takeIf { it.isJsonArray }?.asJsonArray
    ?.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }.orEmpty()
internal fun JsonObject.next() = str("nextPageToken").ifBlank { null }
internal fun JsonObject.requireId() = str("id").ifBlank { throw IOException("Identificador ausente na resposta.") }

private fun String.decodeTitle(): String = replace("&quot;", "\"").replace("&#39;", "'")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

internal fun JsonObject.item(source: Source, kind: Kind, reduced: Boolean = false): Item? {
    val snippet = obj("snippet")
    val stats = obj("statistics")
    val id = when (source) {
        Source.SUBSCRIPTIONS, Source.SUBSCRIPTION_VIDEOS -> snippet.obj("resourceId").str("channelId")
        Source.SEARCH, Source.SHORTS, Source.LIVE -> obj("id").str("${kind.name.lowercase()}Id")
        Source.PLAYLIST -> snippet.obj("resourceId").str("videoId")
        else -> str("id")
    }
    if (id.isBlank()) return null
    if (kind == Kind.COMMENT) {
        val top = snippet.obj("topLevelComment").obj("snippet")
        return Item(id, top.str("textDisplay"), kind, top.str("authorProfileImageUrl"),
            top.str("authorDisplayName"), top.obj("authorChannelId").str("value"),
            published = top.str("publishedAt"))
    }
    val thumbnails = snippet.obj("thumbnails")
    val sizes = if (reduced) listOf("default", "medium", "high") else listOf("high", "medium", "default")
    val image = sizes.firstNotNullOfOrNull {
        thumbnails.obj(it).str("url").takeIf { url -> url.startsWith("https://") }
    }.orEmpty()
    val title = snippet.str("title")
    return Item(
        id = id,
        title = if (source == Source.SEARCH) title.decodeTitle() else title,
        kind = kind,
        image = image,
        channel = snippet.str("channelTitle"),
        channelId = if (kind == Kind.CHANNEL) id else snippet.str("channelId"),
        description = snippet.str("description"),
        published = snippet.str("publishedAt"),
        duration = obj("contentDetails").str("duration"),
        views = stats.str("viewCount"),
        live = snippet.str("liveBroadcastContent") == "live",
        banner = obj("brandingSettings").obj("image").str("bannerExternalUrl"),
        subscribers = if (stats.str("hiddenSubscriberCount") == "true") "" else stats.str("subscriberCount"),
        subscriptionId = if (source == Source.SUBSCRIPTIONS) str("id") else ""
    )
}

internal data class Endpoint(val path: String, val params: Map<String, String>, val kind: Kind)

private const val VIDEO_PARTS = "snippet,statistics,contentDetails"

internal fun Query.endpoint(page: String?): Endpoint {
    val params = mutableMapOf("part" to "snippet", "maxResults" to "20")
    if (!page.isNullOrBlank()) params["pageToken"] = page
    fun filter(key: String, value: String) {
        if (value.isNotBlank()) params[key] = value
    }
    fun single() {
        params.remove("maxResults")
        params.remove("pageToken")
        params["id"] = id
    }
    var result = Kind.VIDEO
    val path = when (source) {
        Source.POPULAR -> {
            params["part"] = VIDEO_PARTS
            params["chart"] = "mostPopular"
            params["regionCode"] = "BR"
            filter("videoCategoryId", category)
            "videos"
        }
        Source.LIKED -> {
            params["part"] = VIDEO_PARTS
            params["myRating"] = "like"
            "videos"
        }
        Source.VIDEO -> {
            single()
            params["part"] = VIDEO_PARTS
            "videos"
        }
        Source.SEARCH, Source.LIVE, Source.SHORTS -> {
            result = if (source == Source.SEARCH) kind else Kind.VIDEO
            params["type"] = result.name.lowercase()
            params["regionCode"] = "BR"
            params["order"] = order
            filter("relevanceLanguage", language)
            filter("channelId", id)
            filter("q", text.trim())
            filter("publishedAfter", after)
            if (result == Kind.VIDEO) {
                filter("videoCategoryId", category)
                if (source == Source.LIVE) params["eventType"] = "live"
                else filter("videoDuration", if (source == Source.SHORTS) "short" else duration)
            }
            "search"
        }
        Source.SUBSCRIPTIONS, Source.SUBSCRIPTION_VIDEOS -> {
            if (source == Source.SUBSCRIPTION_VIDEOS) params["maxResults"] = "5"
            params["mine"] = "true"
            params["order"] = "alphabetical"
            result = Kind.CHANNEL
            "subscriptions"
        }
        Source.CHANNEL -> {
            single()
            params["part"] = "snippet,statistics,brandingSettings"
            result = Kind.CHANNEL
            "channels"
        }
        Source.CHANNEL_PLAYLISTS, Source.MY_PLAYLISTS -> {
            if (source == Source.MY_PLAYLISTS) params["mine"] = "true" else params["channelId"] = id
            result = Kind.PLAYLIST
            "playlists"
        }
        Source.PLAYLIST -> {
            params["playlistId"] = id
            "playlistItems"
        }
        Source.COMMENTS -> {
            params["videoId"] = id
            params["textFormat"] = "plainText"
            params["order"] = "relevance"
            result = Kind.COMMENT
            "commentThreads"
        }
        Source.CATEGORIES -> {
            params.remove("maxResults")
            params.remove("pageToken")
            params["regionCode"] = "BR"
            params["hl"] = language.ifBlank { "pt" }
            result = Kind.CATEGORY
            "videoCategories"
        }
    }
    return Endpoint(path, params, result)
}
