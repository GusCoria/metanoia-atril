package io.github.guscoria.metanoiaatril.data.db

import androidx.annotation.ColorInt
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Resaltado de un libro (RF-MAR-003): fragmento, ubicación y color, sin título ni descripción. Depende del EPUB, que
 * se reconoce por su huella; si el libro se elimina, el resaltado se conserva para recuperarlo (RF-MAR-007).
 */
@Entity(tableName = "highlights", indices = [Index("book_hash")])
data class HighlightEntity(
    /** UUID: identifica el resaltado en las copias de seguridad (docs/03, §5). */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_hash") val bookHash: String,
    /** Locator de Readium del fragmento, en JSON. */
    @ColumnInfo(name = "locator_json") val locatorJson: String,
    val text: String,
    /** Color ARGB. */
    @ColorInt val color: Int,
    val chapter: String?,
    /** Página del pie del lector (posición de Readium). */
    val page: Int?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
)
