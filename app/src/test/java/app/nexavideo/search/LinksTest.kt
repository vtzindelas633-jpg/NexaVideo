package app.nexavideo.search

import org.junit.Assert.*
import org.junit.Test

class LinksTest {
    @Test fun acceptsYouTubeLinkFormats() {
        val id = "A-b_0123456"
        listOf("youtu.be/$id?t=4", "www.youtube.com/watch?a=42&v=$id",
            "m.youtube.com/shorts/$id", "youtube.com/live/$id").forEach {
            assertEquals(id, youtubeId("https://$it"))
        }
    }

    @Test fun rejectsImpersonationAndScriptInputs() {
        listOf("http://youtu.be/A-b_0123456", "https://youtube.com.evil.org/watch?v=A-b_0123456",
            "https://youtube.com@evil.org/watch?v=A-b_0123456", "https://youtu.be/abc'alert(1)",
            "https://youtu.be/abc", "informação").forEach { assertNull(youtubeId(it)) }
    }
}
