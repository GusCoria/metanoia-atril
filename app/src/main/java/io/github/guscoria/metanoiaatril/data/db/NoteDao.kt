package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert
    suspend fun insert(note: NoteEntity)

    /** Mis notas: las que no están en la papelera, de la más reciente a la más antigua. */
    @Query("SELECT * FROM notes WHERE deleted_at IS NULL ORDER BY created_at DESC")
    fun observeActive(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observe(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): NoteEntity?

    /** Nota creada desde el resaltado, fuera de la papelera (N-13). */
    @Query("SELECT id FROM notes WHERE highlight_id = :highlightId AND deleted_at IS NULL ORDER BY created_at LIMIT 1")
    fun observeForHighlight(highlightId: String): Flow<String?>

    /** Solo si cambia: la fecha de modificación indica ediciones reales (RF-NOT-010). */
    @Query("UPDATE notes SET content = :content, modified_at = :modifiedAt WHERE id = :id AND content != :content")
    suspend fun updateContent(id: String, content: String, modifiedAt: Long)

    /** Título automático (RF-NOT-007): solo si no tiene uno, y sin contar como edición. */
    @Query("UPDATE notes SET title = :title WHERE id = :id AND title = ''")
    suspend fun fillTitle(id: String, title: String)

    @Query("UPDATE notes SET title = :title, modified_at = :modifiedAt WHERE id = :id AND title != :title")
    suspend fun updateTitle(id: String, title: String, modifiedAt: Long)

    /** Borra una nota que se dejó sin escribir nada: no hay nada que conservar ni que llevar a la papelera. */
    @Query("DELETE FROM notes WHERE id = :id AND quote IS NULL AND content = '' AND title = ''")
    suspend fun deleteIfEmpty(id: String)

    /** Cambia o quita (todo null) la asociación actual. No es una edición del texto: no cambia la fecha (RF-NOT-010). */
    @Query(
        "UPDATE notes SET linked_book_hash = :hash, linked_book_title = :title, linked_book_authors = :authors, " +
            "linked_chapter = :chapter, linked_chapter_href = :chapterHref, " +
            "link_suspended = 0 WHERE id = :id",
    )
    suspend fun updateLink(id: String, hash: String?, title: String?, authors: String?, chapter: String?, chapterHref: String?)

    /** Notas fuera de la papelera cuyo libro se eliminó, con la asociación sin recuperar (RF-NOT-018). */
    @Query("SELECT * FROM notes WHERE link_suspended = 1 AND deleted_at IS NULL ORDER BY created_at")
    fun observeSuspended(): Flow<List<NoteEntity>>

    /** Las [recovered] vuelven a su libro y las [rejected] quedan sin libro; no cuenta como edición. */
    @Transaction
    suspend fun resolveSuspended(recovered: List<String>, rejected: List<String>) {
        reactivateLinks(recovered)
        rejected.forEach { updateLink(it, null, null, null, null, null) }
    }

    @Query("UPDATE notes SET link_suspended = 0 WHERE id IN (:ids)")
    suspend fun reactivateLinks(ids: List<String>)

    /** Papelera (RF-NOT-019): la eliminada más reciente primero. */
    @Query("SELECT * FROM notes WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC")
    fun observeTrash(): Flow<List<NoteEntity>>

    /** Solo notas que ya están en la papelera: nada se borra definitivamente sin pasar por ella. */
    @Query("DELETE FROM notes WHERE id = :id AND deleted_at IS NOT NULL")
    suspend fun deleteForever(id: String)

    @Query("DELETE FROM notes WHERE deleted_at IS NOT NULL")
    suspend fun emptyTrash()

    /** Las que llevan en la papelera desde antes de [time]. */
    @Query("DELETE FROM notes WHERE deleted_at IS NOT NULL AND deleted_at < :time")
    suspend fun deleteTrashedBefore(time: Long)

    /** null la saca de la papelera. */
    @Query("UPDATE notes SET deleted_at = :deletedAt WHERE id = :id")
    suspend fun setDeleted(id: String, deletedAt: Long?)

    /** Selección múltiple (RF-NOT-020). */
    @Query("UPDATE notes SET deleted_at = :deletedAt WHERE id IN (:ids)")
    suspend fun setDeletedAll(ids: List<String>, deletedAt: Long?)

    @Query("DELETE FROM notes WHERE id IN (:ids) AND deleted_at IS NOT NULL")
    suspend fun deleteForeverAll(ids: List<String>)
}
