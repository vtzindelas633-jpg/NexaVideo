package app.nexavideo.qa

import app.nexavideo.authentication.Profile
import app.nexavideo.authentication.READ
import app.nexavideo.authentication.WRITE
import app.nexavideo.search.normalizeSearch
import org.junit.Assert.*
import org.junit.Test

class ConsentSearchTest {
    @Test fun rejectMissingOrPartiallyGrantedScopes() {
        assertThrows(IllegalArgumentException::class.java) { Profile().authorized(emptyList(), false) }
        assertThrows(IllegalArgumentException::class.java) { Profile().authorized(listOf(READ), true) }
        assertThrows(IllegalArgumentException::class.java) { Profile().authorized(listOf(WRITE + ".invalid"), true) }
    }

    @Test fun writeAccessRequiresExplicitRequestEvenWhenAlreadyGranted() {
        val scopes = listOf(READ, WRITE)
        val initial = Profile(expired = true).authorized(scopes, false)
        assertTrue(initial.canRead)
        assertFalse(initial.expired)
        assertFalse(initial.canWrite)
        assertTrue(initial.authorized(scopes, true).canWrite)
    }

    @Test fun naturalQueriesPreserveAccentsAndBoundLength() {
        assertEquals("aprender karatê", normalizeSearch("  Encontre vídeos para aprender karatê "))
        assertEquals("astronomia", normalizeSearch("Por favor, mostre vídeos sobre astronomia"))
        assertEquals("C++ & Kotlin", normalizeSearch("C++ & Kotlin"))
        assertEquals(300, normalizeSearch("a".repeat(400)).length)
    }
}
