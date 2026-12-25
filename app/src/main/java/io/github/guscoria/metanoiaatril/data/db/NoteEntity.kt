package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A lo que vuelve una nota al salir sin guardar. Vacía si nunca se guardó. */
data class SavedVersion(
    val title: String,
    val content: String,
    @ColumnInfo(name = "modified_at") val modifiedAt: Long,
)

/**
 * Una nota de Mis notas (RF-NOT, docs/10). Guarda una copia del libro, el autor y el capítulo para que la nota se
 * conserve si el libro se elimina (RF-NOT-017); el libro se reconoce por su huella.
 *
 * Dos ubicaciones distintas (RF-NOT-006): la original (libro, capítulo, cita y página donde se creó), que no cambia
 * nunca, y la asociación actual (`linked_*`). Una nota creada desde un libro es solo de ese libro y capítulo; las de Mis
 * notas no tienen ubicación original ([bookHash] null) y el usuario las asocia, las cambia o les quita el libro.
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
    @ColumnInfo(name = "linked_book_hash") val linkedBookHash: String? = null,
    @ColumnInfo(name = "linked_book_title") val linkedBookTitle: String? = null,
    @ColumnInfo(name = "linked_book_authors") val linkedBookAuthors: String? = null,
    @ColumnInfo(name = "linked_chapter") val linkedChapter: String? = null,
    /** Capítulo elegido por el usuario (href del índice del EPUB): se vuelve a él en lugar de a la página original. */
    @ColumnInfo(name = "linked_chapter_href") val linkedChapterHref: String? = null,
    /**
     * Resaltado del que se creó (RF-NOT-005), para "Ver nota" (N-13); null si no viene de uno. Si el resaltado se
     * elimina, el id se queda: así "Deshacer" recupera también el vínculo.
     */
    @ColumnInfo(name = "highlight_id") val highlightId: String? = null,
    /** Color del resaltado al convertirlo: la nota lo mantiene aunque el resaltado cambie (docs/10, N-14). */
    @ColumnInfo(name = "highlight_color") val highlightColor: Int? = null,
    /**
     * El libro asociado se eliminó: `linked_*` queda como dato histórico y no vuelve a ser una asociación activa, aunque
     * el libro se reimporte, hasta que el usuario lo autorice (RF-NOT-017, RF-NOT-018).
     */
    @ColumnInfo(name = "link_suspended", defaultValue = "0") val linkSuspended: Boolean = false,
    /** La última versión guardada con «Guardar», mientras haya algo escrito después; null si no lo hay (RF-NOT-010). */
    @Embedded(prefix = "saved_") val saved: SavedVersion? = null,
) {
    /** Sigue asociada al libro donde se creó: la página y la cita originales le corresponden. */
    val inOriginalBook: Boolean get() = bookHash != null && linkedBookHash == bookHash
}
