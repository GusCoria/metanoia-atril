package io.github.guscoria.metanoiaatril.data.book

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.services.cover

/** Resultado de importar un archivo; se muestra al usuario uno por archivo (RF-IMP-001). */
sealed interface ImportResult {
    val fileName: String

    data class Imported(override val fileName: String, val title: String) : ImportResult

    /** Mismo archivo que un libro eliminado: vuelve con su progreso, resaltados y colecciones (docs/11, E-4). */
    data class Restored(override val fileName: String, val title: String, val bookId: Long) : ImportResult

    /** Mismo archivo que un libro cuyo EPUB se había perdido: se repuso (docs/11, D-1). */
    data class FileReplaced(override val fileName: String, val title: String, val bookId: Long) : ImportResult

    /** Parece otra edición de un libro que ya está. No se ha importado: hay que preguntar (docs/11, D-2 y D-3). */
    data class Similar(override val fileName: String, val uri: Uri, val existing: BookEntity) : ImportResult

    /** El usuario prefirió no añadir la otra edición. */
    data class Skipped(override val fileName: String, val existingTitle: String) : ImportResult

    /** Mismo contenido que un libro existente; se conserva el existente (RF-IMP-005, decisión de la Fase 1). */
    data class Duplicate(override val fileName: String, val existingTitle: String) : ImportResult

    data class Failed(override val fileName: String, val reason: ImportFailure) : ImportResult
}

enum class ImportFailure {
    /** No se pudo leer el archivo de origen. */
    UNREADABLE,

    /** No es un EPUB (RF-IMP-007). */
    NOT_EPUB,

    /** EPUB que Readium no puede interpretar. El original no se modifica (RF-IMP-004, alcance v1). */
    DAMAGED,

    /** La carpeta de Atril no existe, ya no es accesible o no se pudo escribir en ella. */
    DESTINATION_UNAVAILABLE,

    /** Se buscaba el archivo de un libro y este es otro (docs/11, etapa 2 de la carpeta). */
    NOT_THIS_BOOK,

    /** No queda espacio para copiarlo: no es culpa del archivo. */
    NO_SPACE,

    /** Error no previsto; queda registrado en el log. */
    UNEXPECTED,
}

/**
 * Importa EPUB de uno en uno. El archivo de origen nunca se modifica: se copia a un temporal,
 * se valida con Readium y solo entonces se guarda en su destino y se registra. Si ya está en `libros`,
 * se registra donde está, sin copiarlo (docs/11, V-3).
 */
@Singleton
class BookImporter @Inject constructor(
    private val bookDao: BookDao,
    private val bookFiles: BookFiles,
    private val epubOpener: EpubOpener,
    private val storageSettings: StorageSettings,
) {
    /**
     * [allowSimilar]: el usuario ya aceptó añadirlo aunque se parezca a otro. [only]: libro cuyo archivo se busca; solo vale
     * ese mismo EPUB, porque con otra edición sus notas podrían quedar fuera de sitio.
     */
    suspend fun import(uri: Uri, allowSimilar: Boolean = false, only: BookEntity? = null): ImportResult = withContext(Dispatchers.IO) {
        val fileName = bookFiles.displayName(uri) ?: uri.lastPathSegment ?: uri.toString()
        val temp = bookFiles.tempFile()
        try {
            importVia(temp, uri, fileName, allowSimilar, only)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Un fallo en un archivo no debe detener la importación de los demás (RF-IMP-001).
            if (e.isOutOfSpace()) {
                Log.w(TAG, "Sin espacio al importar $fileName", e)
                ImportResult.Failed(fileName, ImportFailure.NO_SPACE)
            } else {
                Log.e(TAG, "Fallo inesperado al importar $fileName", e)
                ImportResult.Failed(fileName, ImportFailure.UNEXPECTED)
            }
        } finally {
            temp.delete()
        }
    }

    /** Un libro que vino de una copia de seguridad no tiene portada (docs/12): sale de [epub]. */
    suspend fun restoreCover(book: BookEntity, epub: File) {
        if (book.coverPath == null) epubOpener.cover(Uri.fromFile(epub))?.let { saveCover(book.contentHash, it) }?.let { bookDao.setCover(book.id, it) }
    }

    /** Si no cabe, el libro se queda sin portada: su archivo ya está guardado. */
    private fun saveCover(contentHash: String, cover: Bitmap): String? = try {
        bookFiles.saveCover(contentHash, cover)
    } catch (e: IOException) {
        Log.w(TAG, "Sin espacio para la portada", e)
        null
    }

    private suspend fun importVia(temp: File, uri: Uri, fileName: String, allowSimilar: Boolean, only: BookEntity?): ImportResult {
        suspend fun store(): StoredBook? {
            val folder = storageSettings.folders.first()?.books ?: return null
            return bookFiles.inside(uri, folder) ?: bookFiles.store(temp, fileName, folder)
        }
        val contentHash = bookFiles.copyAndHash(uri, temp) ?: return ImportResult.Failed(fileName, ImportFailure.UNREADABLE)
        if (only != null && only.contentHash != contentHash) return ImportResult.Failed(fileName, ImportFailure.NOT_THIS_BOOK)
        val known = bookDao.findByHash(contentHash)
        if (known != null && known.deletedAt == null) {
            if (bookFiles.isReadable(known.fileUri.toUri())) return ImportResult.Duplicate(fileName, known.title)
            val stored = store() ?: return ImportResult.Failed(fileName, ImportFailure.DESTINATION_UNAVAILABLE)
            bookDao.updateFile(known.id, stored.uri.toString(), stored.location)
            restoreCover(known, temp)
            return ImportResult.FileReplaced(fileName, known.title, known.id)
        }

        // Todo EPUB es un ZIP. La copia lleva la extensión .epub y Readium tomaría cualquier otro archivo por un EPUB dañado.
        if (!temp.isZip()) return ImportResult.Failed(fileName, ImportFailure.NOT_EPUB)
        val publication = when (val opened = epubOpener.open(Uri.fromFile(temp))) {
            is EpubOpenResult.Success -> opened.publication
            EpubOpenResult.NotEpub -> return ImportResult.Failed(fileName, ImportFailure.NOT_EPUB)
            is EpubOpenResult.Damaged -> {
                Log.w(TAG, "EPUB dañado $fileName: ${opened.detail}")
                return ImportResult.Failed(fileName, ImportFailure.DAMAGED)
            }
            // La copia temporal ya se leyó entera: si Readium no puede leerla, el problema es el contenido.
            is EpubOpenResult.Unreadable -> {
                Log.w(TAG, "EPUB ilegible $fileName: ${opened.detail}")
                return ImportResult.Failed(fileName, ImportFailure.DAMAGED)
            }
        }
        try {
            val metadata = publication.metadata
            val title = metadata.title?.takeIf(String::isNotBlank) ?: fileName.removeSuffix(".epub")
            val authors = metadata.authors.joinToString(", ") { it.name }.ifBlank { null }
            // Un libro eliminado que vuelve ya estuvo en la biblioteca: no se pregunta otra vez.
            if (known == null && !allowSimilar) {
                bookDao.observeAll().first().find { it.isSameWork(title, authors) }
                    ?.let { return ImportResult.Similar(fileName, uri, it) }
            }
            val stored = store() ?: return ImportResult.Failed(fileName, ImportFailure.DESTINATION_UNAVAILABLE)
            // Sin portada no se genera una artificial (RF-IMP-003).
            val coverPath = publication.cover()?.let { saveCover(contentHash, it) }
            val now = System.currentTimeMillis()
            if (known != null) {
                // Los metadatos son los mismos: el archivo es idéntico.
                bookDao.update(
                    known.copy(
                        coverPath = coverPath,
                        storageLocation = stored.location,
                        fileUri = stored.uri.toString(),
                        addedAt = now,
                        deletedAt = null,
                    ),
                )
                return ImportResult.Restored(fileName, known.title, known.id)
            }
            bookDao.insert(
                BookEntity(
                    contentHash = contentHash,
                    title = title,
                    authors = authors,
                    language = metadata.languages.firstOrNull(),
                    publisher = metadata.publishers.joinToString(", ") { it.name }.ifBlank { null },
                    coverPath = coverPath,
                    storageLocation = stored.location,
                    fileUri = stored.uri.toString(),
                    addedAt = now,
                ),
            )
            return ImportResult.Imported(fileName, title)
        } finally {
            publication.close()
        }
    }

    private fun File.isZip(): Boolean = inputStream().use { input ->
        val head = ByteArray(ZIP_SIGNATURE.size)
        input.read(head) == head.size && head.contentEquals(ZIP_SIGNATURE)
    }

    private companion object {
        const val TAG = "BookImporter"
        val ZIP_SIGNATURE = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    }
}
