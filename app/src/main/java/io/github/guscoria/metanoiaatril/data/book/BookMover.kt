package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

enum class MoveResult {
    MOVED,

    /** El libro ya está en su sitio nuevo, pero el archivo anterior no se pudo borrar. */
    OLD_FILE_LEFT,
    ALREADY_THERE,

    /** El archivo no se puede leer o ya no es el que se importó. No cambia nada (docs/11, U-6). */
    SOURCE_UNAVAILABLE,

    /** No se pudo escribir en el destino, o la copia salió mal. No cambia nada. */
    DESTINATION_FAILED,
}

/** Cambia de sitio el EPUB de un libro sin tocar su registro ni sus anotaciones (RF-IMP-002; docs/11, etapa 5b). */
@Singleton
class BookMover @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val bookFiles: BookFiles,
) {
    suspend fun move(book: BookEntity, destination: BookDestination): MoveResult = withContext(Dispatchers.IO) {
        val source = book.fileUri.toUri()
        if (bookFiles.isIn(book, destination)) return@withContext MoveResult.ALREADY_THERE
        val temp = File.createTempFile("move", ".epub", context.cacheDir)
        try {
            if (bookFiles.copyAndHash(source, temp) != book.contentHash) return@withContext MoveResult.SOURCE_UNAVAILABLE
            val fileName = bookFiles.displayName(source)?.takeIf { book.storageLocation == StorageLocation.EXTERNAL }
                ?: epubFileName(book.title)
            // A partir de aquí se termina aunque se cierre la pantalla: a medias quedaría un archivo suelto.
            withContext(NonCancellable) { store(book, temp, fileName, destination) }
        } finally {
            temp.delete()
        }
    }

    /** El archivo anterior solo se borra con la copia comprobada y la ficha actualizada (U-3). */
    private suspend fun store(book: BookEntity, temp: File, fileName: String, destination: BookDestination): MoveResult {
        val stored = bookFiles.store(temp, fileName, book.contentHash, destination) ?: return MoveResult.DESTINATION_FAILED
        if (bookFiles.copyAndHash(stored.uri, temp) != book.contentHash) {
            bookFiles.deleteEpub(stored)
            return MoveResult.DESTINATION_FAILED
        }
        bookDao.updateFile(book.id, stored.uri.toString(), stored.location)
        val old = StoredBook(book.fileUri.toUri(), book.storageLocation)
        return if (bookFiles.deleteEpub(old)) MoveResult.MOVED else MoveResult.OLD_FILE_LEFT
    }
}

private val FORBIDDEN_IN_FILE_NAMES = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
private const val FILE_NAME_MAX_CHARS = 80

/** Nombre de archivo a partir del título: la copia privada no conserva el original (U-5). */
internal fun epubFileName(title: String): String {
    val clean = title.replace(FORBIDDEN_IN_FILE_NAMES, " ").replace(Regex(" +"), " ").take(FILE_NAME_MAX_CHARS).trim(' ', '.')
    return clean.ifEmpty { "libro" } + ".epub"
}
