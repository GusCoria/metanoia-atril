package io.github.guscoria.metanoiaatril.data.bookmark

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.BookmarkDao
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import org.readium.r2.shared.publication.Locator

/** Lo más que se puede escribir. La especificación no pone límite; sin él, un texto enorme no se podría volver a leer. */
const val BOOKMARK_TITLE_MAX_CHARS = 100
const val BOOKMARK_DESCRIPTION_MAX_CHARS = 2000

/** Los marcadores de los libros (docs/14, etapa 2). */
@Singleton
class BookmarkRepository @Inject constructor(private val dao: BookmarkDao) {
    fun observeForBook(bookHash: String): Flow<List<BookmarkEntity>> = dao.observeForBook(bookHash)

    /** Los de todos los libros, también los que ya no están en la biblioteca (RF-MAR-007). */
    fun observeAll(): Flow<List<BookmarkEntity>> = dao.observeAll()

    suspend fun get(id: String): BookmarkEntity? = dao.get(id)

    /** Marca la página que empieza en [locator] con [text]. */
    suspend fun create(book: BookEntity, locator: Locator, text: String, chapter: String?): BookmarkEntity {
        val now = System.currentTimeMillis()
        val bookmark = BookmarkEntity(
            id = UUID.randomUUID().toString(),
            bookHash = book.contentHash,
            locatorJson = locator.toJSON().toString(),
            pageText = pageText(text),
            chapter = chapter,
            page = locator.locations.position,
            createdAt = now,
            modifiedAt = now,
        )
        dao.insert(listOf(bookmark))
        return bookmark
    }

    suspend fun edit(id: String, title: String, description: String) = dao.edit(id, title.trim(), description.trim(), System.currentTimeMillis())

    /** Sin papelera (RF-MAR-008): para deshacerlo, [restore]. */
    suspend fun delete(bookmarks: List<BookmarkEntity>) = dao.delete(bookmarks.map { it.id })

    suspend fun restore(bookmarks: List<BookmarkEntity>) = dao.insert(bookmarks)
}

/** El principio de una página para las listas: sin los saltos ni los guiones ocultos del archivo, y cortado entre palabras. */
internal fun pageText(raw: String): String {
    val text = raw.replace("\u00AD", "").replace(WHITESPACE, " ").trim()
    if (text.length <= PAGE_TEXT_MAX_CHARS) return text
    val cut = text.take(PAGE_TEXT_MAX_CHARS)
    return cut.substringBeforeLast(' ').trimEnd { !it.isLetterOrDigit() } + "…"
}

private const val PAGE_TEXT_MAX_CHARS = 200
private val WHITESPACE = Regex("\\s+")
