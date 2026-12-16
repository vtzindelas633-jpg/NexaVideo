package app.nexavideo.search

import java.net.URI

internal fun youtubeId(text: String): String? {
    val url = runCatching { URI(text.trim()) }.getOrNull() ?: return null
    if (url.scheme != "https" || url.userInfo != null || url.port != -1) return null
    val path = url.path.orEmpty()
    val id = when (url.host?.lowercase()) {
        "youtu.be" -> path.removePrefix("/")
        "youtube.com", "m.youtube.com", "www.youtube.com", "music.youtube.com" -> when {
            path == "/watch" -> url.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("v=") }?.drop(2)
            path.substringBeforeLast('/') in listOf("/shorts", "/live", "/embed") -> path.substringAfterLast('/')
            else -> null
        }
        else -> null
    }
    return id?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]{11}")) }
}
