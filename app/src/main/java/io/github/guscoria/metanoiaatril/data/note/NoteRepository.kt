package io.github.guscoria.metanoiaatril.data.note

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.db.NoteDao
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.readium.r2.shared.publication.Locator

@Singleton
class NoteRepository @Inject constructor(private val dao: NoteDao) {

    fun observeNotes(): Flow<List<NoteEntity>> = dao.observeActive()

    fun observeNote(id: String): Flow<NoteEntity?> = dao.observe(id)

    fun observeTrash(): Flow<List<NoteEntity>> = dao.observeTrash()

    /** Al restaurar vuelve con su asociación anterior: eliminar no la toca (RF-NOT-019). */
    suspend fun restore(ids: List<String>) = dao.setDeletedAll(ids, null)

    suspend fun deleteForever(ids: List<String>) = dao.deleteForeverAll(ids)

    suspend fun emptyTrash() = dao.emptyTrash()

    /** Borra sin avisar las que cumplieron su plazo en la papelera (RF-NOT-019). */
    suspend fun purgeExpired() = dao.deleteTrashedBefore(System.currentTimeMillis() - TRASH_DAYS_MS)

    suspend fun getNote(id: String): NoteEntity? = dao.get(id)

    /** Guarda una cita del libro y devuelve el id de la nota. El fragmento ya viene validado ([QUOTE_MAX_CHARS]). */
    suspend fun createFromQuote(
        book: BookEntity,
        quote: String,
        chapter: String?,
        locator: Locator,
        highlight: HighlightEntity? = null,
        /** El que escribió el usuario al crearla (S-4); vacío o null: el automático (RF-NOT-007). */
        title: String? = null,
    ): String {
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
            title = title?.replace('\n', ' ')?.trim()?.take(TITLE_MAX_CHARS)?.trimEnd()?.ifEmpty { null } ?: autoTitle(quote),
            createdAt = now,
            modifiedAt = now,
            linkedBookHash = book.contentHash,
            linkedBookTitle = book.title,
            linkedBookAuthors = book.authors,
            linkedChapter = chapter,
            highlightId = highlight?.id,
            highlightColor = highlight?.color,
        )
        dao.insert(note)
        return note.id
    }

    fun observeForHighlight(highlightId: String): Flow<String?> = dao.observeForHighlight(highlightId)

    /** Nota sin libro (RF-NOT-002, nota independiente), vacía hasta que se escriba. */
    suspend fun createFree(): String = insert(NoteEntity(newId(), null, null, null, null, null, null, null, title = "", createdAt = 0, modifiedAt = 0))

    /** Nota del capítulo que se está leyendo, sin fragmento (RF-NOT-003). [locator] permite volver a ese punto. */
    suspend fun createForChapter(book: BookEntity, chapter: String?, locator: Locator): String = insert(
        NoteEntity(
            id = newId(),
            bookHash = book.contentHash,
            bookTitle = book.title,
            bookAuthors = book.authors,
            chapter = chapter,
            quote = null,
            locatorJson = locator.toJSON().toString(),
            page = locator.locations.position,
            title = "",
            createdAt = 0,
            modifiedAt = 0,
            linkedBookHash = book.contentHash,
            linkedBookTitle = book.title,
            linkedBookAuthors = book.authors,
            linkedChapter = chapter,
        ),
    )

    /** Asocia una nota de Mis notas a [book] y, si se elige, a un capítulo de su índice (RF-NOT-004, RF-NOT-006). */
    suspend fun link(id: String, book: BookEntity, chapter: String?, chapterHref: String?) =
        dao.updateLink(id, book.contentHash, book.title, book.authors, chapter, chapterHref)

    /** Quita el libro a una nota de Mis notas (RF-NOT-006). */
    suspend fun unlink(id: String) = dao.updateLink(id, null, null, null, null, null)

    /** Notas que esperan la decisión del usuario, por la huella de su libro (RF-NOT-018). */
    fun observeSuspended(): Flow<Map<String, List<NoteEntity>>> =
        dao.observeSuspended().map { notes -> notes.filter { it.linkedBookHash != null }.groupBy { it.linkedBookHash!! } }

    suspend fun recover(ids: List<String>) = dao.reactivateLinks(ids)

    private suspend fun insert(note: NoteEntity): String {
        val now = System.currentTimeMillis()
        dao.insert(note.copy(createdAt = now, modifiedAt = now))
        return note.id
    }

    private fun newId() = UUID.randomUUID().toString()

    suspend fun updateContent(id: String, markdown: String) {
        dao.updateContent(id, markdown, System.currentTimeMillis())
    }

    suspend fun updateTitle(id: String, title: String) {
        dao.updateTitle(id, title, System.currentTimeMillis())
    }

    suspend fun confirm(id: String) = dao.confirm(id)

    /** Descarta lo escrito desde el último «Guardar». La que nunca se guardó queda vacía, y desaparece. */
    suspend fun discard(id: String) {
        dao.discard(id)
        finishEditing(id)
    }

    /**
     * Al cerrar la nota: si no tiene título, el automático (RF-NOT-007), con el texto ya escrito y no con lo que había
     * en la primera pausa; si se dejó vacía, se descarta.
     */
    suspend fun finishEditing(id: String) {
        val note = dao.get(id) ?: return
        if (note.title.isBlank() && note.content.isNotBlank()) dao.fillTitle(id, autoTitle(NoteMarkdown.plainText(note.content)))
        dao.deleteIfEmpty(id)
    }

    private val _lastDeleted = MutableStateFlow<List<String>>(emptyList())

    /** Notas recién eliminadas, mientras se puede deshacer. Las avisa la navegación, sea cual sea la pantalla. */
    val lastDeleted: StateFlow<List<String>> = _lastDeleted.asStateFlow()

    /** Las envía a la papelera (docs/10, N-4): no se borra nada definitivamente. */
    suspend fun delete(ids: List<String>) {
        dao.setDeletedAll(ids, System.currentTimeMillis())
        _lastDeleted.value = ids
    }

    suspend fun undoDelete(ids: List<String>) {
        dao.setDeletedAll(ids, null)
        forgetDeleted()
    }

    fun forgetDeleted() {
        _lastDeleted.value = emptyList()
    }
}

/** Días que una nota pasa en la papelera antes de borrarse (RF-NOT-019). */
const val TRASH_DAYS = 30
private const val TRASH_DAYS_MS = TRASH_DAYS * 24L * 60 * 60 * 1000

/** Fecha en que una nota de la papelera se borrará definitivamente. */
fun NoteEntity.purgeAt(): Long? = deletedAt?.plus(TRASH_DAYS_MS)
