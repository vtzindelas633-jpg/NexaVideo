package app.nexavideo.database

import android.content.Context
import androidx.room.*
import app.nexavideo.domain.Item
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

@Entity
data class Entry(
    @PrimaryKey val id: String,
    val title: String = "",
    val channel: String = "",
    val image: String = "",
    val cached: Long = 0,
    val watched: Long = 0,
    val seconds: Int = 0,
    val favorite: Boolean = false,
    val folder: String = "",
    val collections: String = "",
    val tags: String = "",
    val note: String = "",
    val goal: String = "",
    val done: Boolean = false
) {
    fun item() = Item(id, title.ifBlank { "YouTube · $id" }, image = image, channel = channel)
    // Local edits and progress writes must not extend the lifetime of stale metadata.
    fun updated(video: Item) = if (video.title == "YouTube · $id" ||
        (title == video.title && channel == video.channel && image == video.image)
    ) this else copy(
        title = video.title, channel = video.channel, image = video.image,
        cached = System.currentTimeMillis()
    )
}

@Entity
data class SearchTerm(@PrimaryKey val term: String, val time: Long)

@Dao
interface Shelf {
    @Query("SELECT * FROM Entry ORDER BY watched DESC, cached DESC")
    fun entries(): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE watched > 0 AND seconds > 0 ORDER BY watched DESC LIMIT 12")
    fun continuing(): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE id = :id")
    suspend fun get(id: String): Entry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: Entry)

    @Query("DELETE FROM Entry WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE Entry SET cached=0, title='', channel='', image='' WHERE cached != 0 AND cached < :cutoff")
    suspend fun expire(cutoff: Long)

    @Query("SELECT term FROM SearchTerm ORDER BY time DESC")
    fun searches(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSearch(term: SearchTerm)

    @Query("DELETE FROM SearchTerm WHERE term NOT IN (SELECT term FROM SearchTerm ORDER BY time DESC LIMIT 50)")
    suspend fun trimSearches()

    @Query("DELETE FROM SearchTerm")
    suspend fun clearSearches()

    @Query("DELETE FROM Entry")
    suspend fun clearEntries()
}

@Database(entities = [Entry::class, SearchTerm::class], version = 1, exportSchema = true)
abstract class NexaDatabase : RoomDatabase() {
    abstract fun shelf(): Shelf
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): NexaDatabase =
        Room.databaseBuilder(context, NexaDatabase::class.java, "nexavideo.db").build()
}
