package app.nexavideo.qa

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.nexavideo.MainViewModel
import app.nexavideo.Nexa
import app.nexavideo.authentication.Session
import app.nexavideo.database.Entry
import app.nexavideo.database.NexaDatabase
import app.nexavideo.domain.Item
import app.nexavideo.library.Library
import app.nexavideo.network.YouTube
import app.nexavideo.settings.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "w360dp-h800dp")
class AndroidIntegrationTest {
    // Queue recompositions on the test clock instead of resuming them inline
    // when the background text analysis finishes during a frame.
    @OptIn(ExperimentalTestApi::class)
    @get:Rule val ui = createComposeRule(effectContext = kotlinx.coroutines.test.StandardTestDispatcher())
    private lateinit var db: NexaDatabase
    private lateinit var app: Application
    private lateinit var library: Library

    @Before fun prepareDatabase() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, NexaDatabase::class.java).build()
        library = Library(db)
    }

    @After fun closeDatabase() { db.close() }

    @Test fun navigationWithoutCredentialsAndSearchDraftRestoration() {
        val offline = YouTube({ error("No external calls in tests") }, { "" }, { emptyMap() }, { null }, {})
        val model = MainViewModel(library, Settings(app), Session(app), offline)
        ui.setContent { Nexa(model) }
        ui.mainClock.advanceTimeBy(1000)
        ui.onNodeWithText("Busca").performClick()
        ui.onNodeWithText("NexaSearch").assertIsDisplayed()
        ui.onNode(hasSetTextAction()).performTextInput("karatê")
        ui.onNodeWithContentDescription("Preferências").performClick()
        ui.onNodeWithText("Preferências").assertIsDisplayed()
        ui.onNodeWithContentDescription("Voltar").performClick()
        ui.onNode(hasSetTextAction()).assertTextContains("karatê")
        ui.onNodeWithText("Biblioteca").performClick()
        ui.onNodeWithText("Neste dispositivo").assertIsDisplayed()
        ui.onNodeWithContentDescription("Conta").performClick()
        ui.onNodeWithText("Sua conta").assertIsDisplayed()
        ui.onNodeWithContentDescription("Voltar").performClick()
        ui.onNodeWithText("Neste dispositivo").assertIsDisplayed()
        // Typing by itself must not submit a search or write history.
        runBlocking { assertTrue(library.searches.first().isEmpty()) }
    }

    @Test fun directPlaybackValidatesLinksAndAiAllowsLocalUseWithoutAKey() {
        val offline = YouTube({ error("No external calls in tests") }, { "" }, { emptyMap() }, { null }, {})
        val model = MainViewModel(library, Settings(app), Session(app), offline)
        ui.setContent { Nexa(model) }
        ui.mainClock.advanceTimeBy(1000)
        ui.onNodeWithText("Abrir no NexaPlayer").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextInput("https://youtu.be/A-b_0123456")
        ui.onNodeWithText("Abrir no NexaPlayer").assertIsEnabled()
        ui.onNodeWithText("NexaAI").performClick()
        ui.onNodeWithText("Enviar local").assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextInput("Plano de estudos de astronomia")
        ui.onNodeWithText("Enviar local").performClick()
        ui.waitUntil(10000) {
            ui.onAllNodesWithText("Limpar conversa e conexão").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Limpar conversa e conexão").performClick()
        ui.onNodeWithText("Enviar local").assertIsNotEnabled()
    }

    @Test fun roomPreservesUserDataWhileExpiringMetadataAndSupportsDeletion() = runBlocking {
        val video = Item("id", "Título")
        library.progress(video, 105)
        assertTrue(library.note(video, "Aula 1"))
        assertTrue(library.collect("Estudos", listOf(video)))
        assertEquals(105, library.position(video.id))
        assertEquals("Estudos", library.get(video.id).collections)
        assertEquals("Aula 1", library.notes.first().single().second)
        val old = Entry("old", "Expirado", image = "https://example.org/", cached = 1, note = "Meu texto")
        db.shelf().put(old)
        val expired = library.entries.first().single { it.id == old.id }
        assertEquals(old.copy(cached = 0, title = "", image = ""), expired)
        repeat(52) { library.search("busca $it") }
        assertEquals(50, library.searches.first().size)
        assertTrue(library.clearAll())
        assertTrue(library.searches.first().isEmpty())
        assertTrue(library.entries.first().isEmpty())
    }
}
