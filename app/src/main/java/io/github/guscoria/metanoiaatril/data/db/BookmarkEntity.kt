package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Marcador de un libro (RF-MAR-005): la página que se veía al ponerlo. Como los resaltados, depende del EPUB y se conserva
 * si el libro se elimina (RF-MAR-007).
 */
@Entity(tableName = "bookmarks", indices = [Index("book_hash")])
data class BookmarkEntity(
    /** UUID: identifica el marcador en las copias de seguridad (docs/03, §5). */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "book_hash") val bookHash: String,
    /** Locator de Readium del principio de la página, en JSON. */
    @ColumnInfo(name = "locator_json") val locatorJson: String,
    /** Principio de la página; vacío si no tiene texto. */
    @ColumnInfo(name = "page_text") val pageText: String,
    val chapter: String?,
    /** Página del pie del lector (posición de Readium). */
    val page: Int?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
    /** Opcionales, los escribe el usuario; vacíos si no (docs/14, MA-8). */
    val title: String = "",
    val description: String = "",
)
