package app.nexavideo.ai

import org.junit.Assert.*
import org.junit.Test

class LocalTest {
    @Test fun naturalCommands() {
        assertEquals("karatê", respond("Encontre vídeos para aprender karatê.").topic)
        assertEquals("astronomia", respond("Monte uma lista de vídeos sobre astronomia.").topic)
        assertEquals("tutoriais de Android", respond("Encontre tutoriais de Android.").topic)
        assertEquals("programação", respond("Crie um plano de estudos de programação.").topic)
        assertEquals(4, respond("Quero aprender desenvolvimento de jogos.").searches.size)
    }

    @Test fun followUpUsesCurrentTopic() {
        val result = respond("Plano de estudos sobre isso", "física")
        assertTrue(result.searches.all { it.contains("física") })
        assertEquals(4, result.searches.size)
        assertTrue(respond("Plano de estudos").searches.isEmpty())
    }

    @Test fun summariesAndNotesStayLocal() {
        val result = respond("Resuma: Sol. Lua. Sol.")
        assertEquals("Sol. Lua.", result.answer)
        assertTrue(result.searches.isEmpty())
        val notes = respond("Organize minhas notas sobre Kotlin")
        assertTrue(notes.notes)
        assertEquals("Kotlin", notes.topic)
        assertEquals("solução", keywords("Solução no Android, uma solução.").first())
        assertTrue(summarize("á".repeat(20000)).length <= 850)
    }

    @Test fun proxyRejectsInsecureAndSensitiveUrls() {
        assertNotNull(endpoint("https://example.org/ask"))
        assertNull(endpoint("http://example.org/ask"))
        assertNull(endpoint("https://example.org/ask?token=test"))
        assertNull(endpoint("https://user:pass@example.org/ask"))
        assertNull(endpoint("https://example.org/ask#fragment"))
    }
}
