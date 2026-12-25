package io.github.guscoria.metanoiaatril.data.book

import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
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

    /** El teléfono está lleno. No cambia nada. */
    NO_SPACE,
}

/** Cambia de sitio el EPUB de un libro sin tocar su registro ni sus anotaciones (RF-IMP-002; docs/11, etapa 5b). */
@Singleton
class BookMover @Inject constructor(
    private val bookDao: BookDao,
    private val bookFiles: BookFiles,
) {
    suspend fun isIn(book: BookEntity, folder: Uri): Boolean = withContext(Dispatchers.IO) { bookFiles.isIn(book, folder) }

    /** Los libros con su archivo fuera de [folder]; null si [folder] no se puede leer. */
    suspend fun outside(folder: Uri): List<BookEntity>? = withContext(Dispatchers.IO) {
        if (bookFiles.children(folder) == null) return@withContext null
        bookDao.getAll().filter { !bookFiles.isIn(it, folder) && bookFiles.isReadable(it.fileUri.toUri()) }
    }

    suspend fun move(book: BookEntity, folder: Uri): MoveResult = withContext(Dispatchers.IO) {
        val source = book.fileUri.toUri()
        if (bookFiles.isIn(book, folder)) return@withContext MoveResult.ALREADY_THERE
        val temp = bookFiles.tempFile()
        try {
            if (bookFiles.copyAndHash(source, temp) != book.contentHash) return@withContext MoveResult.SOURCE_UNAVAILABLE
            val currentName = if (book.storageLocation == StorageLocation.EXTERNAL) bookFiles.displayName(source) else null
            val fileName = currentName ?: epubFileName(book.title)
            // A partir de aquí se termina aunque se cierre la pantalla: a medias quedaría un archivo suelto.
            withContext(NonCancellable) { store(book, temp, fileName, folder) }
        } catch (e: Exception) {
            if (!e.isOutOfSpace()) throw e
            Log.w(TAG, "Sin espacio al mover un libro", e)
            MoveResult.NO_SPACE
        } finally {
            temp.delete()
        }
    }

    /** El archivo anterior solo se borra con la copia comprobada y la ficha actualizada (U-3). */
    private suspend fun store(book: BookEntity, temp: File, fileName: String, folder: Uri): MoveResult {
        if (!place(book, temp, fileName, folder)) return MoveResult.DESTINATION_FAILED
        val old = StoredBook(book.fileUri.toUri(), book.storageLocation)
        return if (bookFiles.deleteEpub(old)) MoveResult.MOVED else MoveResult.OLD_FILE_LEFT
    }

    /**
     * Guarda [temp], el EPUB de [book], en [folder] y, ya comprobado, lo pone en su ficha. false si no se pudo escribir.
     * Sin espacio, lanza la excepción. Si algo falla, no queda ningún archivo suelto.
     */
    suspend fun place(book: BookEntity, temp: File, fileName: String, folder: Uri): Boolean {
        val stored = bookFiles.store(temp, fileName, folder) ?: return false
        try {
            if (bookFiles.copyAndHash(stored.uri, temp) != book.contentHash) {
                bookFiles.deleteEpub(stored)
                return false
            }
            bookDao.updateFile(book.id, stored.uri.toString(), stored.location)
            return true
        } catch (e: Exception) {
            // La ficha sigue con el archivo de antes: la copia nueva solo ocuparía sitio.
            bookFiles.deleteEpub(stored)
            throw e
        }
    }
}

private const val TAG = "BookMover"
private val FORBIDDEN_IN_FILE_NAMES = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
private const val FILE_NAME_MAX_CHARS = 80

/** Nombre de archivo a partir del título: la copia privada no conserva el original (U-5). */
internal fun epubFileName(title: String): String {
    val clean = title.replace(FORBIDDEN_IN_FILE_NAMES, " ").replace(Regex(" +"), " ").take(FILE_NAME_MAX_CHARS).trim(' ', '.')
    return clean.ifEmpty { "libro" } + ".epub"
}
