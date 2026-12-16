package app.nexavideo.library

import app.nexavideo.database.Entry
import app.nexavideo.database.NexaDatabase
import app.nexavideo.database.SearchTerm
import app.nexavideo.domain.Item
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

internal fun String.labels() = split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

@Singleton
class Library @Inject constructor(private val db: NexaDatabase) {
    private val dao = db.shelf()
    private val problem = MutableStateFlow<String?>(null)
    val error = problem.asStateFlow()

    private suspend fun <T> safe(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        problem.value = "Falha no armazenamento local. Verifique o espaço disponível e tente novamente."
        fallback
    }

    private fun <T> Flow<List<T>>.guard() = catch {
        problem.value = "Não foi possível ler os dados locais."
        emit(emptyList())
    }

    // Os dados escritos pelo usuário sobrevivem à expiração do cache do YouTube.
    private suspend fun expire() {
        dao.expire(System.currentTimeMillis() - 29L * 86_400_000)
    }

    internal val entries = dao.entries().onStart { expire() }.guard()
    val recent = dao.continuing().onStart { expire() }.guard().map { list -> list.map(Entry::item) }
    val searches = dao.searches().guard()
    val notes = entries.map { list ->
        list.filter { it.note.isNotBlank() }.map { it.item() to it.note }
    }

    suspend fun search(query: String) = safe(Unit) {
        if (query.isNotBlank()) db.withTransaction {
            dao.putSearch(SearchTerm(query.trim().take(300), System.currentTimeMillis()))
            dao.trimSearches()
        }
    }

    suspend fun position(id: String) = safe(0) { dao.get(id)?.seconds ?: 0 }

    internal suspend fun get(id: String) = safe(Entry(id)) { dao.get(id) ?: Entry(id) }

    // Serialize read-modify-write so a player update cannot discard a note.
    internal suspend fun edit(video: Item, change: (Entry) -> Entry): Boolean = safe(false) {
        db.withTransaction {
            val entry = dao.get(video.id) ?: Entry(video.id)
            dao.put(change(entry.updated(video)))
        }
        problem.value = null
        true
    }

    suspend fun progress(video: Item, seconds: Int) {
        edit(video) { it.copy(seconds = seconds.coerceAtLeast(0), watched = System.currentTimeMillis()) }
    }

    suspend fun collect(name: String, videos: List<Item>): Boolean = safe(false) {
        val label = name.replace(',', ' ').trim().take(80)
        if (label.isEmpty() || videos.isEmpty()) return@safe false
        db.withTransaction {
            videos.forEach { video ->
                val entry = (dao.get(video.id) ?: Entry(video.id)).updated(video)
                dao.put(entry.copy(collections = (entry.collections.labels() + label).distinct().joinToString(", ")))
            }
        }
        true
    }

    suspend fun note(video: Item, text: String) = edit(video) { it.copy(note = text.take(10000)) }

    internal suspend fun delete(id: String) = safe(false) { dao.delete(id); true }
    internal suspend fun clearSearches() = safe(false) { dao.clearSearches(); true }
    internal suspend fun clearAll() = safe(false) {
        db.withTransaction {
            dao.clearSearches()
            dao.clearEntries()
        }
        true
    }
}
