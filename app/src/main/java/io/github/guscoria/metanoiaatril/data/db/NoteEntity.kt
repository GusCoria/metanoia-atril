package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Una nota de Mis notas (RF-NOT, docs/10). Guarda una copia del libro, el autor y el capítulo para que la nota se
 * conserve si el libro se elimina (RF-NOT-017); el libro se reconoce por su huella.
 */
@Entity(tableName = "notes", indices = [Index("book_hash")])
data class NoteEntity(
    /** UUID: identifica la nota en las copias de seguridad (docs/03, §5). */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_hash") val bookHash: String?,
    @ColumnInfo(name = "book_title") val bookTitle: String?,
    @ColumnInfo(name = "book_authors") val bookAuthors: String?,
    val chapter: String?,
    /** Fragmento citado, tal como se seleccionó (RF-NOT-008: hasta 5000 caracteres). */
    val quote: String?,
    /** Locator de Readium de la cita, en JSON: permite volver a la página. */
    @ColumnInfo(name = "locator_json") val locatorJson: String?,
    /** Página del pie del lector (posición de Readium). */
    val page: Int?,
    val title: String,
    /** Texto propio del usuario: vacío en las citas recién guardadas. */
    val content: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
    /** Cuándo se envió a la papelera; null si no está en ella. */
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
)
