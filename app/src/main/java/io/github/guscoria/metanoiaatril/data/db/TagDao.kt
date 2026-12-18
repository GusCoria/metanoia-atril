package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Query(
        "SELECT tags.id, tags.name, COUNT(notes.id) AS notes FROM tags " +
            "LEFT JOIN note_tags ON note_tags.tag_id = tags.id " +
            "LEFT JOIN notes ON notes.id = note_tags.note_id AND notes.deleted_at IS NULL " +
            "GROUP BY tags.id",
    )
    fun observeAll(): Flow<List<TagWithCount>>

    @Query("SELECT note_tags.note_id, note_tags.tag_id, tags.name FROM note_tags JOIN tags ON tags.id = note_tags.tag_id")
    fun observeNoteTags(): Flow<List<NoteTag>>

    @Query("SELECT * FROM tags WHERE `key` = :key")
    suspend fun findByKey(key: String): TagEntity?

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun get(id: Long): TagEntity?

    /** -1 si ya existe una con la misma clave. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addToNote(link: NoteTagEntity)

    @Query("DELETE FROM note_tags WHERE note_id = :noteId AND tag_id = :tagId")
    suspend fun removeFromNote(noteId: String, tagId: Long)

    @Query("SELECT note_id FROM note_tags WHERE tag_id = :tagId")
    suspend fun noteIds(tagId: Long): List<String>

    /** Sus asociaciones se borran con ella (RF-NOT-013); las notas no se tocan. */
    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun delete(id: Long)

    /** Solo las notas que aún existen: alguna pudo borrarse definitivamente entretanto. */
    @Query("INSERT OR IGNORE INTO note_tags (note_id, tag_id) SELECT id, :tagId FROM notes WHERE id IN (:noteIds)")
    suspend fun addToNotes(tagId: Long, noteIds: List<String>)

    @Query("DELETE FROM note_tags WHERE note_id IN (:noteIds) AND tag_id IN (:tagIds)")
    suspend fun removeFromNotes(noteIds: List<String>, tagIds: List<Long>)

    @Query("DELETE FROM note_tags WHERE note_id IN (:noteIds)")
    suspend fun clearNotes(noteIds: List<String>)

    /** Pone las etiquetas en las notas; con [replace], antes les quita las que tenían (RF-NOT-020). */
    @Transaction
    suspend fun tagNotes(noteIds: List<String>, tagIds: List<Long>, replace: Boolean) {
        if (replace) clearNotes(noteIds)
        tagIds.forEach { addToNotes(it, noteIds) }
    }

    /** Busca o crea la etiqueta con esa clave y devuelve su id. */
    @Transaction
    suspend fun obtain(name: String, key: String): Long {
        findByKey(key)?.let { return it.id }
        return insert(TagEntity(name = name, key = key))
    }

    /** Deshace [delete]: con el mismo id, o se une a la que se haya creado con el mismo nombre entretanto. */
    @Transaction
    suspend fun restore(tag: TagEntity, noteIds: List<String>) {
        val id = insert(tag).takeIf { it != -1L } ?: findByKey(tag.key)?.id ?: return
        addToNotes(id, noteIds)
    }
}
