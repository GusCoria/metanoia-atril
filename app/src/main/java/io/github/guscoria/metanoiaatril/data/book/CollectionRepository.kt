package io.github.guscoria.metanoiaatril.data.book

import android.graphics.Bitmap
import android.graphics.Rect
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionBookEntity
import io.github.guscoria.metanoiaatril.data.db.CollectionDao
import io.github.guscoria.metanoiaatril.data.db.CollectionEntity
import io.github.guscoria.metanoiaatril.data.note.normalizeTag
import io.github.guscoria.metanoiaatril.data.note.tagKey
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

const val COLLECTION_MAX_CHARS = 40

/** Una colección con sus libros disponibles en la biblioteca, su imagen de portada si el usuario la eligió y si está fijada. */
data class CollectionWithBooks(
    val id: String,
    val name: String,
    val books: List<BookEntity>,
    val coverPath: String? = null,
    val pinned: Boolean = false,
)

/** Colección borrada, con lo necesario para deshacerlo (docs/11, C-5). */
class DeletedCollection internal constructor(internal val collection: CollectionEntity, internal val bookHashes: List<String>)

/** Administra las colecciones (RF-BIB-006). Los nombres siguen las mismas reglas que las etiquetas (docs/11, C-4). */
@Singleton
class CollectionRepository @Inject constructor(
    private val dao: CollectionDao,
    private val bookDao: BookDao,
    private val covers: CollectionCovers,
) {
    private val collator = spanishCollator()

    /** En orden alfabético; las asociaciones con libros que no están en la biblioteca no se muestran. */
    fun observeCollections(): Flow<List<CollectionWithBooks>> =
        combine(dao.observeAll(), dao.observeBooks(), bookDao.observeAll()) { collections, links, books ->
            val hashes = links.groupBy({ it.collectionId }, { it.bookHash }).mapValues { it.value.toSet() }
            collections.sortedWith(compareBy(collator) { it.name }).map { collection ->
                val inside = hashes[collection.id].orEmpty()
                CollectionWithBooks(collection.id, collection.name, books.filter { it.contentHash in inside }, collection.coverPath, collection.pinned)
            }
        }

    /** Busca o crea la colección [name]; null si el nombre queda vacío al normalizarlo. */
    suspend fun obtain(name: String): String? {
        val clean = cleanName(name) ?: return null
        return dao.obtain(CollectionEntity(UUID.randomUUID().toString(), clean, tagKey(clean), System.currentTimeMillis()))
    }

    suspend fun rename(id: String, name: String) {
        val clean = cleanName(name) ?: return
        dao.rename(id, clean, tagKey(clean), System.currentTimeMillis())
    }

    /** Fijada, sale como filtro en la biblioteca. */
    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned, System.currentTimeMillis())

    suspend fun addBook(id: String, bookHash: String) = dao.addBooks(listOf(CollectionBookEntity(id, bookHash)))

    suspend fun removeBook(id: String, bookHash: String) = dao.removeBook(id, bookHash)

    /** Varios libros a la vez: [inside] dice en qué colecciones entran (true) o de cuáles salen (false). */
    suspend fun setBooks(bookHashes: List<String>, inside: Map<String, Boolean>, newNames: List<String>) {
        val now = System.currentTimeMillis()
        val created = newNames.mapNotNull(::cleanName).map { CollectionEntity(UUID.randomUUID().toString(), it, tagKey(it), now) }
        dao.setBooks(bookHashes, inside, created)
    }

    suspend fun delete(id: String): DeletedCollection? {
        val collection = dao.get(id) ?: return null
        val hashes = dao.bookHashes(id)
        dao.delete(id)
        return DeletedCollection(collection, hashes)
    }

    /** Si entretanto se creó otra con el mismo nombre, los libros vuelven a ella y la imagen ya no tiene dueña. */
    suspend fun undoDelete(deleted: DeletedCollection) {
        val id = dao.restore(deleted.collection, deleted.bookHashes)
        if (id != deleted.collection.id) discard(deleted)
    }

    /** La eliminación ya no se puede deshacer: se borra su imagen de portada. */
    fun discard(deleted: DeletedCollection) {
        deleted.collection.coverPath?.let(covers::delete)
    }

    /** Pone la parte [crop] de [image] como portada y borra la anterior (P-1 a P-5). Devuelve false si no se pudo guardar. */
    suspend fun setCover(id: String, image: Bitmap, crop: Rect): Boolean {
        val path = covers.save(image, crop) ?: return false
        val old = dao.get(id)
        if (old == null) {
            // La colección se eliminó mientras tanto.
            covers.delete(path)
            return false
        }
        dao.setCover(id, path, System.currentTimeMillis())
        old.coverPath?.let(covers::delete)
        return true
    }

    /** Vuelve a la portada de sus libros. */
    suspend fun clearCover(id: String) {
        val old = dao.get(id)?.coverPath ?: return
        dao.setCover(id, null, System.currentTimeMillis())
        covers.delete(old)
    }

    private fun cleanName(name: String) = normalizeTag(name).take(COLLECTION_MAX_CHARS).trimEnd().ifEmpty { null }
}
