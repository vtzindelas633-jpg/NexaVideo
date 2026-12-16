package app.nexavideo.library

import app.nexavideo.database.Entry
import app.nexavideo.domain.Item
import org.junit.Assert.*
import org.junit.Test

class LibraryTest {
    @Test fun labelsAreDistinctAndTrimmed() {
        assertEquals(listOf("A", "B", "C"), " A ,B, A, C,, ".labels())
    }

    @Test fun metadataRefreshPreservesUserData() {
        val saved = Entry("id", note = "uma nota", seconds = 42, watched = 100, favorite = true)
        val video = Item("id", "Título", channel = "Canal")
        val fresh = saved.updated(video)
        assertEquals("uma nota", fresh.note)
        assertEquals(42, fresh.seconds)
        assertTrue(fresh.favorite)
        assertTrue(fresh.matches("Histórico", ""))
        assertEquals(video, fresh.item())
        assertEquals(fresh, fresh.updated(Entry("id").item()))
    }

    @Test fun localFiltersDoNotConfuseSubstringAndExactLabel() {
        val saved = Entry("id", collections = "Som, Escola", tags = "Aula 10", folder = "Curso", goal = "Estudar")
        assertTrue(saved.matches("Coleções", "Som"))
        assertTrue(saved.matches("Metas", ""))
        assertTrue(saved.matches("Pastas", "Curso"))
        assertFalse(saved.matches("Etiquetas", "Aula 1"))
        assertFalse(saved.matches("Histórico", ""))
        assertFalse(saved.matches("Anotações", ""))
        assertFalse(saved.matches("Favoritos", ""))
    }
}
