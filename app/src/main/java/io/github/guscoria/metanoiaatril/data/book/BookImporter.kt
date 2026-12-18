package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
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

    /** La carpeta externa elegida ya no es accesible o no se pudo escribir en ella. */
    DESTINATION_UNAVAILABLE,

    /** Error no previsto; queda registrado en el log. */
    UNEXPECTED,
}

/**
 * Importa EPUB de uno en uno. El archivo de origen nunca se modifica: se copia a un temporal,
 * se valida con Readium y solo entonces se guarda en su destino y se registra.
 */
@Singleton
class BookImporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val bookFiles: BookFiles,
    private val epubOpener: EpubOpener,
    private val storageSettings: StorageSettings,
) {
    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val fileName = displayName(uri)
        val temp = File.createTempFile("import", ".epub", context.cacheDir)
        try {
            importVia(temp, uri, fileName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Un fallo inesperado en un archivo no debe detener la importación de los demás (RF-IMP-001).
            Log.e(TAG, "Fallo inesperado al importar $fileName", e)
            ImportResult.Failed(fileName, ImportFailure.UNEXPECTED)
        } finally {
            temp.delete()
        }
    }

    private suspend fun importVia(temp: File, uri: Uri, fileName: String): ImportResult {
        val contentHash = copyToTemp(uri, temp) ?: return ImportResult.Failed(fileName, ImportFailure.UNREADABLE)
        val known = bookDao.findByHash(contentHash)
        if (known != null && known.deletedAt == null) return ImportResult.Duplicate(fileName, known.title)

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
            val stored = bookFiles.store(temp, fileName, contentHash, storageSettings.destination.first())
                ?: return ImportResult.Failed(fileName, ImportFailure.DESTINATION_UNAVAILABLE)
            // Sin portada no se genera una artificial (RF-IMP-003).
            val coverPath = publication.cover()?.let { bookFiles.saveCover(contentHash, it) }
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
                    authors = metadata.authors.joinToString(", ") { it.name }.ifBlank { null },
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

    /** Copia el origen al temporal y devuelve su SHA-256, o null si no se pudo leer. */
    private fun copyToTemp(uri: Uri, temp: File): String? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output -> ContentHasher.copyAndHash(input, output) }
        }
    } catch (e: IOException) {
        Log.w(TAG, "No se pudo leer $uri", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Sin permiso para leer $uri", e)
        null
    }

    private fun displayName(uri: Uri): String {
        val queried = try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: SecurityException) {
            null
        }
        return queried ?: uri.lastPathSegment ?: uri.toString()
    }

    private companion object {
        const val TAG = "BookImporter"
    }
}
