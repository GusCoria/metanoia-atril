package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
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

    /** Solo si cambia: la fecha de modificación indica ediciones reales (RF-NOT-010). */
    @Query("UPDATE notes SET content = :content, modified_at = :modifiedAt WHERE id = :id AND content != :content")
    suspend fun updateContent(id: String, content: String, modifiedAt: Long)

    /** null la saca de la papelera. */
    @Query("UPDATE notes SET deleted_at = :deletedAt WHERE id = :id")
    suspend fun setDeleted(id: String, deletedAt: Long?)
}
