package io.github.guscoria.metanoiaatril.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.guscoria.metanoiaatril.data.book.StorageLocation

/** Un libro de la biblioteca. La huella del contenido identifica el EPUB aunque cambie de nombre (RF-IMP-005). */
@Entity(tableName = "books", indices = [Index(value = ["content_hash"], unique = true)])
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** SHA-256 en hexadecimal del archivo importado. */
    @ColumnInfo(name = "content_hash") val contentHash: String,
    val title: String,
    /** Autores separados por ", " tal como los declara el EPUB. */
    val authors: String?,
    val language: String?,
    val publisher: String?,
    /** Ruta absoluta de la miniatura en el almacenamiento privado; null si el EPUB no trae portada. */
    @ColumnInfo(name = "cover_path") val coverPath: String?,
    @ColumnInfo(name = "storage_location") val storageLocation: StorageLocation,
    /** URI file:// (privado) o content:// (carpeta externa) del EPUB; vacía si vino de una copia de seguridad y falta importarlo. */
    @ColumnInfo(name = "file_uri") val fileUri: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
    @ColumnInfo(name = "last_read_at") val lastReadAt: Long? = null,
    /** Locator completo de Readium serializado en JSON (D-LEC-9). */
    @ColumnInfo(name = "locator_json") val locatorJson: String? = null,
    /** Progreso total entre 0 y 1. */
    val progression: Double = 0.0,
    /** Marca "dónde me quedé": última frase leída en voz alta o elegida por el usuario, independiente del progreso de lectura (RF-TTS-005, D-TTS-4). */
    @ColumnInfo(name = "tts_locator_json") val ttsLocatorJson: String? = null,
    /** Cuándo se marcó como terminado; null si no lo está (docs/03, §1.1). */
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    /** Libro favorito (RF-BIB-002, docs/11 F-5). */
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    /**
     * Cuándo se eliminó de la biblioteca; null si está en ella. La ficha se conserva, sin archivo, para recuperar el
     * progreso, los resaltados y las colecciones al reimportar el mismo EPUB (RF-IMP-006, docs/11 E-3).
     */
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
) {
    /** false: no disponible hasta importar su EPUB (docs/12, etapa 3). */
    val hasFile: Boolean get() = fileUri.isNotEmpty()
}
