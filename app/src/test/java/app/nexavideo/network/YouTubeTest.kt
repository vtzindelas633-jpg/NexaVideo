package app.nexavideo.network

import app.nexavideo.domain.*
import app.nexavideo.player.playbackError
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

class YouTubeTest {
    private val server = MockWebServer()
    private var account: String? = null
    private var rejected: String? = null
    private var saver = false
    private val catalog = YouTube(
        { service(server.url("/youtube/v3/").toString()) },
        { "local-test-key" },
        { mapOf("X-Android-Package" to "app.nexavideo") },
        { account },
        { rejected = it },
        { saver }
    )

    @Before fun start() { server.start() }
    @After fun finish() { server.shutdown() }

    private fun respond(body: String, status: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(status).setBody(body))
    }

    @Test fun searchEnrichesInOneRequestAndCachesPublicPage() = runBlocking {
        respond("""{"nextPageToken":"next","items":[{"id":{"videoId":"a"}},{"id":{"videoId":"b"}}]}""")
        respond("""{"items":[{"id":"b","snippet":{"title":"B"}},{"id":"a","statistics":{"viewCount":"42"}}]}""")
        val query = Query(Source.SEARCH, "café & arte", category = "27", duration = "long", order = "viewCount")
        val page = catalog.load(query, "cursor")
        assertEquals("next", page.next)
        assertEquals(listOf("a", "b"), page.items.map { it.id })
        assertEquals("42", page.items.first().views)
        val request = server.takeRequest()
        assertEquals("local-test-key", request.getHeader("X-Goog-Api-Key"))
        assertNull(request.getHeader("Authorization"))
        val url = request.requestUrl!!
        assertEquals("/youtube/v3/search", url.encodedPath)
        assertEquals("cursor", url.queryParameter("pageToken"))
        assertEquals("café & arte", url.queryParameter("q"))
        assertEquals("27", url.queryParameter("videoCategoryId"))
        assertEquals("long", url.queryParameter("videoDuration"))
        assertEquals("viewCount", url.queryParameter("order"))
        assertFalse(url.toString().contains("local-test-key"))
        val batch = server.takeRequest().requestUrl!!
        assertEquals("a,b", batch.queryParameter("id"))
        assertNull(batch.queryParameter("maxResults"))
        assertEquals(page, catalog.load(query, "cursor"))
        assertEquals(2, server.requestCount)
        catalog.clearCache()
        respond("""{"items":[]}""")
        assertTrue(catalog.load(query, "cursor").items.isEmpty())
    }

    @Test fun shortSelectionUsesDurationAndSkipsLiveAndMissingVideos() = runBlocking {
        respond("""{"items":[{"id":{"videoId":"a"}},{"id":{"videoId":"b"}},{"id":{"videoId":"c"}}]}""")
        respond("""{"items":[
          {"id":"a","contentDetails":{"duration":"PT3M"}},
          {"id":"b","contentDetails":{"duration":"PT3M1S"}},
          {"id":"c","contentDetails":{"duration":"PT40S"},"snippet":{"liveBroadcastContent":"live"}}
        ]}""")
        assertEquals("a", catalog.load(Query(Source.SHORTS)).items.single().id)
        assertEquals("short", server.takeRequest().requestUrl!!.queryParameter("videoDuration"))
    }

    @Test fun sessionRequiredAndPrivateResponsesNeverShared() = runBlocking {
        val query = Query(Source.SUBSCRIPTIONS)
        assertTrue(runCatching { catalog.load(query) }.exceptionOrNull() is IOException)
        assertEquals(0, server.requestCount)
        account = "first"
        respond("""{"items":[{"id":"sub","snippet":{"resourceId":{"channelId":"channel"}}}]}""")
        val subscription = catalog.load(query).items.single()
        assertEquals(Kind.CHANNEL, subscription.kind)
        assertEquals("channel", subscription.id)
        assertEquals("sub", subscription.subscriptionId)
        val request = server.takeRequest()
        assertEquals("Bearer first", request.getHeader("Authorization"))
        assertNull(request.getHeader("X-Goog-Api-Key"))
        account = "second"
        respond("""{"items":[]}""")
        assertTrue(catalog.load(query).items.isEmpty())
        assertEquals("Bearer second", server.takeRequest().getHeader("Authorization"))
    }

    @Test fun subscriptionSampleUsesActualUploadPlaylistAndKeepsCursor() = runBlocking {
        account = "test"
        respond("""{"nextPageToken":"more","items":[{"id":"sub","snippet":{"resourceId":{"channelId":"channel"}}}]}""")
        respond("""{"items":[{"contentDetails":{"relatedPlaylists":{"uploads":"uploads"}}}]}""")
        respond("""{"items":[{"snippet":{"resourceId":{"videoId":"a"}}},{"snippet":{"resourceId":{"videoId":"b"}}}]}""")
        respond("""{"items":[{"id":"a","snippet":{"publishedAt":"2026-01-01"}},{"id":"b","snippet":{"publishedAt":"2026-02-01"}}]}""")
        val page = catalog.load(Query(Source.SUBSCRIPTION_VIDEOS))
        assertEquals(listOf("b", "a"), page.items.map { it.id })
        assertEquals("more", page.next)
        assertEquals("5", server.takeRequest().requestUrl!!.queryParameter("maxResults"))
        assertEquals("channel", server.takeRequest().requestUrl!!.queryParameter("id"))
        assertEquals("uploads", server.takeRequest().requestUrl!!.queryParameter("playlistId"))
        assertEquals("a,b", server.takeRequest().requestUrl!!.queryParameter("id"))
    }

    @Test fun missingUploadPlaylistDoesNotBreakPaging() = runBlocking {
        account = "test"
        respond("""{"nextPageToken":"more","items":[{"id":"sub","snippet":{"resourceId":{"channelId":"channel"}}}]}""")
        respond("""{"items":[{"contentDetails":{"relatedPlaylists":{"uploads":"uploads"}}}]}""")
        respond("{}", 404)
        assertEquals(Page(emptyList(), "more"), catalog.load(Query(Source.SUBSCRIPTION_VIDEOS)))
    }

    @Test fun mutationsSendOnlyIntendedFields() = runBlocking {
        account = "test"
        respond("""{"id":"PL"}""")
        assertEquals("PL", catalog.createPlaylist("Pessoal"))
        val playlist = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
        assertEquals("private", playlist.obj("status").str("privacyStatus"))
        respond("""{"id":"item"}""")
        catalog.add("PL", "video")
        val added = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject.obj("snippet")
        assertEquals("video", added.obj("resourceId").str("videoId"))
        assertEquals("PL", added.str("playlistId"))
        respond("""{"id":"comment"}""")
        catalog.comment("video", " Minha opinião ")
        val comment = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject.obj("snippet")
        assertEquals("video", comment.str("videoId"))
        assertEquals("Minha opinião", comment.obj("topLevelComment").obj("snippet").str("textOriginal"))
        respond("""{"id":"sub"}""")
        assertEquals("sub", catalog.subscribe("channel"))
        val sub = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
        assertEquals("channel", sub.obj("snippet").obj("resourceId").str("channelId"))
        server.enqueue(MockResponse().setResponseCode(204))
        catalog.unsubscribe("sub")
        val deleted = server.takeRequest()
        assertEquals("DELETE", deleted.method)
        assertEquals("sub", deleted.requestUrl!!.queryParameter("id"))
    }

    @Test fun errorsAreActionableAndDoNotExposeApiPayloads() = runBlocking {
        respond("""{"error":{"errors":[{"reason":"quotaExceeded"}]}}""", 403)
        val quota = runCatching { catalog.load(Query(Source.LIVE)) }.exceptionOrNull()
        assertTrue(quota?.message.orEmpty().contains("Limite"))
        account = "expired"
        respond("""{"error":{"message":"secret"}}""", 401)
        val failure = runCatching { catalog.rate("v", true) }.exceptionOrNull()
        assertEquals("expired", rejected)
        assertFalse(failure?.message.orEmpty().contains("secret"))
    }

    @Test fun renamePreservesDescriptionAndTranslations() = runBlocking {
        account = "test"
        respond("""{"items":[{"id":"PL","snippet":{"title":"old","description":"about","defaultLanguage":"pt"},
            "localizations":{"en":{"title":"english","description":"English"}}}]}""")
        respond("""{"id":"PL"}""")
        catalog.renamePlaylist("PL", "novo")
        server.takeRequest()
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        val body = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("novo", body.obj("snippet").str("title"))
        assertEquals("about", body.obj("snippet").str("description"))
        assertEquals("pt", body.obj("snippet").str("defaultLanguage"))
        assertEquals("english", body.obj("localizations").obj("en").str("title"))
        assertFalse(body.has("status"))
    }

    @Test fun unlikeAcceptsNoContentAndBlankCommentNeverPosts() = runBlocking {
        account = "test"
        server.enqueue(MockResponse().setResponseCode(204))
        catalog.rate("id", false)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("none", request.requestUrl!!.queryParameter("rating"))
        assertTrue(runCatching { catalog.comment("id", "  ") }.isFailure)
        assertEquals(1, server.requestCount)
    }

    @Test fun saverPrefersSmallestThumbnail() = runBlocking {
        val json = """{"items":[{"id":"a","snippet":{"thumbnails":{
            "high":{"url":"https://large"},"default":{"url":"https://small"}}}}]}"""
        respond(json)
        assertEquals("https://large", catalog.load(Query(Source.POPULAR)).items.single().image)
        saver = true
        respond(json)
        assertEquals("https://small", catalog.load(Query(Source.POPULAR)).items.single().image)
    }

    @Test fun embedErrorsExplainRestrictionAndIdentity() {
        for (code in listOf("101", "150")) assertTrue(playbackError(code).contains("incorporada"))
        assertTrue(playbackError("153").contains("WebView"))
    }
}
