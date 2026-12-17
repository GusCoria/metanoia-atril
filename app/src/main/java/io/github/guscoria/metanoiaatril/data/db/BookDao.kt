package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY added_at DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE content_hash = :contentHash")
    suspend fun findByHash(contentHash: String): BookEntity?

    @Insert
    suspend fun insert(book: BookEntity): Long

    @Query("UPDATE books SET locator_json = :locatorJson, progression = :progression, last_read_at = :readAt WHERE id = :id")
    suspend fun updatePosition(id: Long, locatorJson: String, progression: Double, readAt: Long)

    @Query("UPDATE books SET tts_locator_json = :locatorJson WHERE id = :id")
    suspend fun updateTtsPosition(id: Long, locatorJson: String)

    @Query("SELECT tts_locator_json FROM books WHERE id = :id")
    fun observeTtsPosition(id: Long): Flow<String?>
}
