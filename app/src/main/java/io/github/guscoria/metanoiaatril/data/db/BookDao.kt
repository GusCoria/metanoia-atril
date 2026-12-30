package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.MapColumn
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    /** Sin los eliminados. Primero lo último leído; después, los libros sin abrir (SQLite deja los nulos al final) y, por último, los terminados. */
    @Query("SELECT * FROM books WHERE deleted_at IS NULL ORDER BY finished_at IS NOT NULL, last_read_at DESC, added_at DESC")
    fun observeAll(): Flow<List<BookEntity>>

    /** Los que se han leído en la pantalla, también los eliminados; lo último, primero (docs/15, ES-16). */
    @Query("SELECT * FROM books WHERE content_hash IN (SELECT book_hash FROM reading_sessions WHERE kind = 'READ') ORDER BY last_read_at DESC")
    fun observeRead(): Flow<List<BookEntity>>

    /** Todos, también los eliminados. */
    @Query("SELECT * FROM books")
    suspend fun getAll(): List<BookEntity>

    /** null si no existe o se eliminó de la biblioteca. */
    @Query("SELECT * FROM books WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: Long): BookEntity?

    /** También los eliminados: quien importa decide si es un duplicado o una reimportación. */
    @Query("SELECT * FROM books WHERE content_hash = :contentHash")
    suspend fun findByHash(contentHash: String): BookEntity?

    @Insert
    suspend fun insert(book: BookEntity): Long

    /** Reimportación: la ficha conservada vuelve con el archivo nuevo. Las notas siguen suspendidas (RF-NOT-018). */
    @Update
    suspend fun update(book: BookEntity)

    /** El archivo cambió de sitio; lo demás no se toca (RF-IMP-002). */
    @Query("UPDATE books SET file_uri = :fileUri, storage_location = :location WHERE id = :id")
    suspend fun updateFile(id: Long, fileUri: String, location: StorageLocation)

    @Query("UPDATE books SET cover_path = :coverPath WHERE id = :id")
    suspend fun setCover(id: Long, coverPath: String)

    /** Saca el libro de la biblioteca y suspende la asociación de sus notas, también las de la papelera (RF-NOT-017). */
    @Transaction
    suspend fun markDeleted(id: Long, deletedAt: Long) {
        suspendNoteLinks(id)
        setDeleted(id, deletedAt)
    }

    @Query("UPDATE books SET deleted_at = :deletedAt, cover_path = NULL WHERE id = :id")
    suspend fun setDeleted(id: Long, deletedAt: Long)

    @Query("UPDATE notes SET link_suspended = 1 WHERE linked_book_hash = (SELECT content_hash FROM books WHERE id = :id)")
    suspend fun suspendNoteLinks(id: Long)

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

    /** El historial con sus libros, también los eliminados; lo último, primero (docs/15). */
    @Query(
        "SELECT b.*, f.finished_at AS read_at, (SELECT COUNT(*) FROM finished_readings e " +
            "WHERE e.book_hash = f.book_hash AND e.finished_at <= f.finished_at) AS number " +
            "FROM finished_readings f JOIN books b ON b.content_hash = f.book_hash ORDER BY f.finished_at DESC",
    )
    fun observeFinishedBooks(): Flow<List<FinishedBook>>

    /** Cuántas veces se ha terminado cada libro, por su huella; sin los que nunca (docs/15, ES-9). */
    @Query("SELECT book_hash, COUNT(*) AS times FROM finished_readings GROUP BY book_hash")
    fun observeTimesFinished(): Flow<Map<@MapColumn("book_hash") String, @MapColumn("times") Int>>

    /** Deja de contar esa lectura; el libro sigue como estuviera (docs/15, ES-5). */
    @Delete
    suspend fun deleteFinishedReading(reading: FinishedReadingEntity)

    @Upsert
    suspend fun saveFinishedReading(reading: FinishedReadingEntity)

    /**
     * "Empezar a leer de nuevo": quita la marca de terminado y reinicia progreso y posiciones (RF-LECT-003).
     * El historial de libros terminados se conserva.
     */
    @Query("UPDATE books SET finished_at = NULL, locator_json = NULL, progression = 0, tts_locator_json = NULL WHERE id = :id")
    suspend fun restart(id: Long)

    @Query("UPDATE books SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    /** Varios libros a la vez (docs/11, V-3). */
    @Query("UPDATE books SET favorite = :favorite WHERE id IN (:ids)")
    suspend fun setFavorites(ids: List<Long>, favorite: Boolean)

    @Query("UPDATE books SET tts_locator_json = :locatorJson WHERE id = :id")
    suspend fun updateTtsPosition(id: Long, locatorJson: String?)

    @Query("SELECT tts_locator_json FROM books WHERE id = :id")
    fun observeTtsPosition(id: Long): Flow<String?>
}
