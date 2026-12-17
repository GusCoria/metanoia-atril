package io.github.guscoria.metanoiaatril.data.note

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteDao
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.readium.r2.shared.publication.Locator

@Singleton
class NoteRepository @Inject constructor(private val dao: NoteDao) {

    fun observeNotes(): Flow<List<NoteEntity>> = dao.observeActive()

    fun observeNote(id: String): Flow<NoteEntity?> = dao.observe(id)

    suspend fun getNote(id: String): NoteEntity? = dao.get(id)

    /** Guarda una cita del libro y devuelve el id de la nota. El fragmento ya viene validado ([QUOTE_MAX_CHARS]). */
    suspend fun createFromQuote(book: BookEntity, quote: String, chapter: String?, locator: Locator): String {
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            id = UUID.randomUUID().toString(),
            bookHash = book.contentHash,
            bookTitle = book.title,
            bookAuthors = book.authors,
            chapter = chapter,
            quote = quote,
            locatorJson = locator.toJSON().toString(),
            page = locator.locations.position,
            title = autoTitle(quote),
            createdAt = now,
            modifiedAt = now,
        )
        dao.insert(note)
        return note.id
    }

    suspend fun updateContent(id: String, markdown: String) {
        dao.updateContent(id, markdown, System.currentTimeMillis())
    }

    private val _lastDeleted = MutableStateFlow<String?>(null)

    /** Nota recién eliminada, mientras se puede deshacer. La avisa la navegación, sea cual sea la pantalla. */
    val lastDeleted: StateFlow<String?> = _lastDeleted.asStateFlow()

    /** La envía a la papelera (docs/10, N-4): no se borra nada definitivamente. */
    suspend fun delete(id: String) {
        dao.setDeleted(id, System.currentTimeMillis())
        _lastDeleted.value = id
    }

    suspend fun undoDelete(id: String) {
        dao.setDeleted(id, null)
        forgetDeleted()
    }

    fun forgetDeleted() {
        _lastDeleted.value = null
    }
}
