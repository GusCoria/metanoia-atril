package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    /** Primero lo último leído; después, los libros sin abrir (SQLite deja los nulos al final) y, por último, los terminados. */
    @Query("SELECT * FROM books ORDER BY finished_at IS NOT NULL, last_read_at DESC, added_at DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): BookEntity?

    @Query("SELECT * FROM books WHERE content_hash = :contentHash")
    suspend fun findByHash(contentHash: String): BookEntity?

    @Insert
    suspend fun insert(book: BookEntity): Long

    @Query("UPDATE books SET locator_json = :locatorJson, progression = :progression, last_read_at = :readAt WHERE id = :id")
    suspend fun updatePosition(id: Long, locatorJson: String, progression: Double, readAt: Long)

    /** Devuelve 0 si ya estaba terminado. */
    @Query("UPDATE books SET finished_at = :finishedAt WHERE id = :id AND finished_at IS NULL")
    suspend fun markFinished(id: Long, finishedAt: Long): Int

    @Query("UPDATE books SET finished_at = NULL WHERE id = :id")
    suspend fun unmarkFinished(id: Long)

    /** "Empezar a leer de nuevo": quita la marca de terminado y reinicia progreso y posiciones (RF-LECT-003). */
    @Query("UPDATE books SET finished_at = NULL, locator_json = NULL, progression = 0, tts_locator_json = NULL WHERE id = :id")
    suspend fun restart(id: Long)

    @Query("UPDATE books SET tts_locator_json = :locatorJson WHERE id = :id")
    suspend fun updateTtsPosition(id: Long, locatorJson: String)

    @Query("SELECT tts_locator_json FROM books WHERE id = :id")
    fun observeTtsPosition(id: Long): Flow<String?>
}
