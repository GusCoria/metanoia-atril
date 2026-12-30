package io.github.guscoria.metanoiaatril.data.book

import android.util.Log
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.db.FinishedReadingEntity
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

@Singleton
class BookRepository @Inject constructor(
    private val bookDao: BookDao,
    private val bookFiles: BookFiles,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) {
    fun observeBooks(): Flow<List<BookEntity>> = bookDao.observeAll()

    suspend fun getBook(id: Long): BookEntity? = bookDao.get(id)

    /**
     * Guarda la posición en cada cambio de ubicación (RF-SYS-003: no depende de onPause).
     * Usa el ámbito de la app para que la escritura termine aunque se cierre el lector.
     */
    fun savePosition(bookId: Long, locator: Locator) {
        val json = locator.toJSON().toString()
        val progression = locator.locations.totalProgression ?: 0.0
        applicationScope.launch {
            bookDao.updatePosition(bookId, json, progression, System.currentTimeMillis())
        }
    }

    /** Devuelve false si el libro ya estaba terminado. */
    suspend fun markFinished(bookId: Long): Boolean = bookDao.markFinished(bookId, System.currentTimeMillis())

    /** Deshace [markFinished] sin tocar la posición. */
    suspend fun unmarkFinished(bookId: Long) = bookDao.unmarkFinished(bookId)

    /** Cada lectura terminada, con su libro, también los eliminados (docs/15). */
    fun observeFinishedBooks(): Flow<List<FinishedBook>> = bookDao.observeFinishedBooks()

    /** Los libros de los que se sabe algún rato de lectura, también los eliminados (docs/15, ES-16). */
    fun observeReadBooks(): Flow<List<BookEntity>> = bookDao.observeRead()

    /** Cuántas veces se ha terminado cada libro, por su huella (docs/15, ES-9). */
    fun observeTimesFinished(): Flow<Map<String, Int>> = bookDao.observeTimesFinished()

    /** Quita [reading] de la cuenta; el libro sigue terminado en la Biblioteca (docs/15, ES-5). */
    suspend fun uncountFinished(reading: FinishedBook) = bookDao.deleteFinishedReading(reading.entity)

    /** Deshace [uncountFinished]. */
    suspend fun countFinished(reading: FinishedBook) = bookDao.saveFinishedReading(reading.entity)

    private val FinishedBook.entity get() = FinishedReadingEntity(book.contentHash, readAt)

    suspend fun restart(bookId: Long) = bookDao.restart(bookId)

    suspend fun setFavorite(bookId: Long, favorite: Boolean) = bookDao.setFavorite(bookId, favorite)

    suspend fun setFavorites(bookIds: List<Long>, favorite: Boolean) = bookDao.setFavorites(bookIds, favorite)

    /**
     * Saca el libro de la biblioteca y borra su archivo (RF-IMP-006). Primero la base de datos: si algo se interrumpe,
     * sobra un archivo, pero nunca queda en la biblioteca un libro que no se puede abrir.
     * Devuelve false si el libro se eliminó pero su archivo no se pudo borrar.
     */
    suspend fun delete(book: BookEntity, alsoExternal: Boolean): Boolean {
        bookDao.markDeleted(book.id, System.currentTimeMillis())
        return withContext(Dispatchers.IO) { bookFiles.delete(book, alsoExternal) }
    }

    /** Mueve la marca "dónde me quedé" (la voz en cada frase, o el usuario), sin tocar el progreso de lectura (D-TTS-4). */
    fun saveTtsPosition(bookId: Long, locator: Locator) {
        val json = locator.toJSON().toString()
        applicationScope.launch { bookDao.updateTtsPosition(bookId, json) }
    }

    /** Deja el libro sin la marca "dónde me quedé" (docs/14, MA-10). */
    fun clearTtsPosition(bookId: Long) {
        applicationScope.launch { bookDao.updateTtsPosition(bookId, null) }
    }

    /** Marca "dónde me quedé"; null si el libro aún no tiene. */
    fun observeTtsPosition(bookId: Long): Flow<Locator?> =
        bookDao.observeTtsPosition(bookId).distinctUntilChanged().map { json -> json?.let { parseLocator(bookId, it) } }

    /** Una posición guardada ilegible no debe impedir leer: se registra y se ignora. */
    fun parseLocator(bookId: Long, json: String): Locator? = try {
        Locator.fromJSON(JSONObject(json))
    } catch (e: JSONException) {
        Log.w(TAG, "Posición guardada no válida para el libro $bookId", e)
        null
    }

    private companion object {
        const val TAG = "BookRepository"
    }
}
