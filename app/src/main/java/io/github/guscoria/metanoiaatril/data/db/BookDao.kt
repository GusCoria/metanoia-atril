package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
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

    /** Marca el libro y lo anota en el historial. Devuelve false, sin anotar nada, si ya estaba terminado. */
    @Transaction
    suspend fun markFinished(id: Long, finishedAt: Long): Boolean {
        val marked = setFinished(id, finishedAt) > 0
        if (marked) addToHistory(id)
        return marked
    }

    /** Deshace [markFinished], también en el historial. */
    @Transaction
    suspend fun unmarkFinished(id: Long) {
        removeFromHistory(id)
        clearFinished(id)
    }

    @Query("UPDATE books SET finished_at = :finishedAt WHERE id = :id AND finished_at IS NULL")
    suspend fun setFinished(id: Long, finishedAt: Long): Int

    @Query("UPDATE books SET finished_at = NULL WHERE id = :id")
    suspend fun clearFinished(id: Long)

    @Query("INSERT INTO finished_readings (book_hash, finished_at) SELECT content_hash, finished_at FROM books WHERE id = :id")
    suspend fun addToHistory(id: Long)

    @Query(
        "DELETE FROM finished_readings WHERE book_hash = (SELECT content_hash FROM books WHERE id = :id) " +
            "AND finished_at = (SELECT finished_at FROM books WHERE id = :id)",
    )
    suspend fun removeFromHistory(id: Long)

    @Query("SELECT * FROM finished_readings ORDER BY finished_at")
    suspend fun getFinishedReadings(): List<FinishedReadingEntity>

    /**
     * "Empezar a leer de nuevo": quita la marca de terminado y reinicia progreso y posiciones (RF-LECT-003).
     * El historial de libros terminados se conserva.
     */
    @Query("UPDATE books SET finished_at = NULL, locator_json = NULL, progression = 0, tts_locator_json = NULL WHERE id = :id")
    suspend fun restart(id: Long)

    @Query("UPDATE books SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE books SET tts_locator_json = :locatorJson WHERE id = :id")
    suspend fun updateTtsPosition(id: Long, locatorJson: String)

    @Query("SELECT tts_locator_json FROM books WHERE id = :id")
    fun observeTtsPosition(id: Long): Flow<String?>
}
