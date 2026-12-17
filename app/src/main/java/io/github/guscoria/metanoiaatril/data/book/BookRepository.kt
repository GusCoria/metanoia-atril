package io.github.guscoria.metanoiaatril.data.book

import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Locator

@Singleton
class BookRepository @Inject constructor(
    private val bookDao: BookDao,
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
}
