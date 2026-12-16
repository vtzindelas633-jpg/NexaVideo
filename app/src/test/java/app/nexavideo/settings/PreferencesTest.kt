package app.nexavideo.settings

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesTest {
    @Test fun defaultsAreDefinedForFreshInstall() {
        assertEquals(Prefs(), mutablePreferencesOf().decode())
    }

    @Test fun customizationRoundTripDoesNotOverwriteEncryptedKey() {
        val key = stringPreferencesKey("protected_api_key")
        val values = mutablePreferencesOf(key to "ciphertext")
        val expected = Prefs(
            "Claro", 0xFFAABBCC, 0xFF001122, true, true, "arte, ciência",
            "1,27", 0.25f, "date", "es", true, true, true
        )
        values.encode(expected)
        assertEquals(expected, values.decode())
        assertEquals("ciphertext", values[key])
    }

    @Test fun clampsInputToPreferenceLimits() {
        val values = mutablePreferencesOf()
        values.encode(Prefs(motion = 3f, interests = "a".repeat(400)))
        assertEquals(300, values.decode().interests.length)
        assertEquals(1f, values.decode().motion, 0f)
    }
}
