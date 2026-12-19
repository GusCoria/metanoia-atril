package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * Un EPUB visto en la carpeta de libros que no pertenece a ningún libro de la biblioteca (docs/11, etapa 7). Evita volver
 * a leer entero un archivo que no ha cambiado, y recuerda los que el usuario no quiso añadir.
 */
@Entity(tableName = "folder_files")
data class FolderFileEntity(
    @PrimaryKey val uri: String,
    val size: Long,
    val modified: Long,
    /** SHA-256, la misma huella que [BookEntity.contentHash]. */
    val hash: String,
    /** null si el archivo no es un EPUB legible. */
    val title: String?,
    val authors: String?,
    val dismissed: Boolean = false,
)

@Dao
interface FolderFileDao {
    @Query("SELECT * FROM folder_files")
    suspend fun getAll(): List<FolderFileEntity>

    @Upsert
    suspend fun save(file: FolderFileEntity)

    /** Deja solo [files]: los demás ya no están en la carpeta. */
    @Transaction
    suspend fun replaceAll(files: List<FolderFileEntity>) {
        clear()
        files.forEach { save(it) }
    }

    @Query("DELETE FROM folder_files")
    suspend fun clear()

    @Query("UPDATE folder_files SET dismissed = 1 WHERE hash = :hash")
    suspend fun dismiss(hash: String)
}
