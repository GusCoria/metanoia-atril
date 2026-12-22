package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collection_books")
    fun observeBooks(): Flow<List<CollectionBookEntity>>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun get(id: String): CollectionEntity?

    @Query("SELECT * FROM collections WHERE `key` = :key")
    suspend fun findByKey(key: String): CollectionEntity?

    /** -1 si ya existe una con el mismo id o la misma clave. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(collection: CollectionEntity): Long

    /** No hace nada si otra colección ya tiene esa clave. */
    @Query("UPDATE OR IGNORE collections SET name = :name, `key` = :key, modified_at = :modifiedAt WHERE id = :id")
    suspend fun rename(id: String, name: String, key: String, modifiedAt: Long)

    @Query("UPDATE collections SET cover_path = :coverPath, modified_at = :modifiedAt WHERE id = :id")
    suspend fun setCover(id: String, coverPath: String?, modifiedAt: Long)

    @Query("UPDATE collections SET pinned = :pinned, modified_at = :modifiedAt WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, modifiedAt: Long)

    /** Sus asociaciones se borran con ella; los libros no se tocan (RF-BIB-006). */
    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBooks(links: List<CollectionBookEntity>)

    @Query("DELETE FROM collection_books WHERE collection_id = :id AND book_hash = :bookHash")
    suspend fun removeBook(id: String, bookHash: String)

    @Query("DELETE FROM collection_books WHERE collection_id = :id AND book_hash IN (:bookHashes)")
    suspend fun removeBooks(id: String, bookHashes: List<String>)

    /**
     * Pone los libros [bookHashes] en las colecciones marcadas true de [inside] y en las [created], y los quita de las
     * marcadas false; todo o nada (docs/11, V-4 y V-6).
     */
    @Transaction
    suspend fun setBooks(bookHashes: List<String>, inside: Map<String, Boolean>, created: List<CollectionEntity>) {
        val into = inside.filterValues { it }.keys + created.map { obtain(it) }
        addBooks(into.flatMap { id -> bookHashes.map { CollectionBookEntity(id, it) } })
        inside.filterValues { !it }.keys.forEach { removeBooks(it, bookHashes) }
    }

    @Query("SELECT book_hash FROM collection_books WHERE collection_id = :id")
    suspend fun bookHashes(id: String): List<String>

    /** Guarda [collection], o usa la que ya tenga su clave, y devuelve el id de la que queda. */
    @Transaction
    suspend fun obtain(collection: CollectionEntity): String {
        findByKey(collection.key)?.let { return it.id }
        insert(collection)
        return collection.id
    }

    /** Deshace [delete]; si entretanto se creó otra con el mismo nombre, los libros se unen a ella. Devuelve su id. */
    @Transaction
    suspend fun restore(collection: CollectionEntity, bookHashes: List<String>): String {
        val id = obtain(collection)
        addBooks(bookHashes.map { CollectionBookEntity(id, it) })
        return id
    }
}
