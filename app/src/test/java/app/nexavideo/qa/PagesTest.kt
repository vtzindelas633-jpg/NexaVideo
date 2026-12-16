package app.nexavideo.qa

import app.nexavideo.core.Pages
import app.nexavideo.domain.*
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class PagesTest {
    private class FeedSource(val answer: suspend (String?) -> Page) : Catalog {
        val requests = mutableListOf<String?>()
        override suspend fun load(query: Query, page: String?): Page {
            requests.add(page)
            return answer(page)
        }
        override suspend fun rate(video: String, like: Boolean) = error("unexpected mutation")
        override suspend fun liked(video: String): Boolean = error("unexpected read")
        override suspend fun subscription(channel: String): String? = error("unexpected read")
        override suspend fun subscribe(channel: String) = error("unexpected mutation")
        override suspend fun unsubscribe(subscriptionId: String) = error("unexpected mutation")
        override suspend fun createPlaylist(title: String) = error("unexpected mutation")
        override suspend fun renamePlaylist(id: String, title: String) = error("unexpected mutation")
        override suspend fun add(playlist: String, video: String) = error("unexpected mutation")
        override suspend fun comment(video: String, text: String) = error("unexpected mutation")
    }

    private val video = Item("a", "Primeiro")
    private val channel = Item("a", "Mesmo ID", Kind.CHANNEL)
    private val query = Query(Source.SEARCH, text = "astronomia")

    @Test fun repeatedTokenStopsPaginationAndRefreshReplacesResults() = runTest {
        val source = FeedSource { cursor ->
            when (cursor) {
                null -> Page(listOf(video), "next")
                "next" -> Page(listOf(video, channel), "last")
                else -> Page(emptyList(), "next")
            }
        }
        val data = Pages(source, query)
        repeat(3) { data.fetch() }
        assertEquals(listOf(video, channel), data.rows)
        assertNull(data.next)
        data.fetch(true)
        assertEquals(listOf(video), data.rows)
        assertEquals("next", data.next)
        assertEquals(listOf(null, "next", "last", null), source.requests)
    }

    @Test fun timeoutDoesNotDiscardFirstPageOrSkipFailedPage() = runTest {
        var hanging = true
        val source = FeedSource { cursor ->
            if (cursor == null) Page(listOf(video), "next")
            else if (hanging) awaitCancellation() else Page(listOf(channel))
        }
        val data = Pages(source, query)
        data.fetch()
        data.fetch()
        assertTrue(data.error.orEmpty().contains("Tempo"))
        assertFalse(data.busy)
        assertEquals(listOf(video), data.rows)
        hanging = false
        data.fetch()
        assertEquals(listOf(null, "next", "next"), source.requests)
        assertEquals(listOf(video, channel), data.rows)
        assertNull(data.error)
    }

    @Test fun concurrentRequestsCoalesceAndCancellationDoesNotBecomeAnError() = runTest {
        val source = FeedSource { awaitCancellation() }
        val data = Pages(source, query)
        val request = launch(start = CoroutineStart.UNDISPATCHED) { data.fetch() }
        assertTrue(data.busy)
        data.fetch()
        assertEquals(1, source.requests.size)
        request.cancelAndJoin()
        assertFalse(data.busy)
        assertNull(data.error)
    }

    @Test fun requestUrlDoesNotLeakThroughErrorText() = runTest {
        val data = Pages(FeedSource { throw IOException("Failed https://example.org/?q=private") }, query)
        data.fetch()
        assertNotNull(data.error)
        assertFalse(data.error!!.contains("private"))
    }
}
