package io.github.guscoria.metanoiaatril.data.book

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

/** Una colección con sus libros disponibles en la biblioteca. */
data class CollectionWithBooks(val id: String, val name: String, val books: List<BookEntity>)

/** Colección borrada, con lo necesario para deshacerlo (docs/11, C-5). */
class DeletedCollection internal constructor(internal val collection: CollectionEntity, internal val bookHashes: List<String>)

/** Administra las colecciones (RF-BIB-006). Los nombres siguen las mismas reglas que las etiquetas (docs/11, C-4). */
@Singleton
class CollectionRepository @Inject constructor(private val dao: CollectionDao, private val bookDao: BookDao) {
    private val collator = spanishCollator()

    /** En orden alfabético; las asociaciones con libros que no están en la biblioteca no se muestran. */
    fun observeCollections(): Flow<List<CollectionWithBooks>> =
        combine(dao.observeAll(), dao.observeBooks(), bookDao.observeAll()) { collections, links, books ->
            val hashes = links.groupBy({ it.collectionId }, { it.bookHash }).mapValues { it.value.toSet() }
            collections.sortedWith(compareBy(collator) { it.name }).map { collection ->
                val inside = hashes[collection.id].orEmpty()
                CollectionWithBooks(collection.id, collection.name, books.filter { it.contentHash in inside })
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

    suspend fun addBook(id: String, bookHash: String) = dao.addBooks(listOf(CollectionBookEntity(id, bookHash)))

    suspend fun removeBook(id: String, bookHash: String) = dao.removeBook(id, bookHash)

    suspend fun delete(id: String): DeletedCollection? {
        val collection = dao.get(id) ?: return null
        val hashes = dao.bookHashes(id)
        dao.delete(id)
        return DeletedCollection(collection, hashes)
    }

    suspend fun undoDelete(deleted: DeletedCollection) = dao.restore(deleted.collection, deleted.bookHashes)

    private fun cleanName(name: String) = normalizeTag(name).take(COLLECTION_MAX_CHARS).trimEnd().ifEmpty { null }
}
