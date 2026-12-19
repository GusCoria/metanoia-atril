package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.FolderFileDao
import io.github.guscoria.metanoiaatril.data.db.FolderFileEntity
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Un libro de la carpeta que se puede añadir. Los [similar], [deleted] y descartados salen sin marcar (V-4, V-5). */
data class FolderBook(val file: FolderFileEntity, val similar: Boolean, val deleted: Boolean) {
    val suggested get() = !similar && !deleted && !file.dismissed
}

/** [unreadable]: archivos .epub que no se pudieron leer como EPUB. */
data class FolderFindings(val books: List<FolderBook>, val unreadable: Int)

/**
 * Busca libros nuevos en la carpeta elegida en Ajustes (docs/11, etapa 7), sin copiarlos ni modificarlos. También vuelve a
 * enlazar los libros cuyo archivo se renombró o se movió dentro de la carpeta (V-6).
 */
@Singleton
class BookFolder @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val storageSettings: StorageSettings,
    private val bookDao: BookDao,
    private val fileDao: FolderFileDao,
    private val bookFiles: BookFiles,
    private val epubOpener: EpubOpener,
) {
    private class Listed(val uri: Uri, val size: Long, val modified: Long)

    /** "Ahora no": no se vuelve a preguntar sola por ellos hasta reiniciar la app. */
    private val postponed = mutableSetOf<String>()

    /**
     * Pone al día lo que se sabe de la carpeta. Devuelve false si hay una carpeta elegida y no se puede leer.
     * [onProgress] solo se llama si hay archivos que leer enteros: los nuevos o cambiados.
     */
    suspend fun refresh(onProgress: (current: Int, total: Int) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val folder = storageSettings.destination.first() as? BookDestination.ExternalFolder ?: return@withContext true
        val inUse = bookDao.getAll().filter { it.deletedAt == null }.map { it.fileUri }.toSet()
        val files = list(folder.treeUri)?.filter { it.uri.toString() !in inUse } ?: return@withContext false
        val known = fileDao.getAll()
        val byUri = known.associateBy { it.uri }
        val dismissed = known.filter { it.dismissed }.map { it.hash }.toSet()
        fun cached(file: Listed) = byUri[file.uri.toString()]?.takeIf { it.size == file.size && it.modified == file.modified }
        val total = files.count { cached(it) == null }
        var current = 0
        val seen = files.mapNotNull { file ->
            ensureActive()
            cached(file) ?: run {
                onProgress(++current, total)
                // Se guarda uno a uno: si se interrumpe, la próxima vez continúa donde iba.
                read(file, dismissed)?.also { fileDao.save(it) }
            }
        }
        // Solo se escribe si cambió algo: esta búsqueda se repite cada vez que se ve la biblioteca.
        if (total > 0 || seen.size != known.size) fileDao.replaceAll(seen)
        relink(seen)
        true
    }

    /** Libros que se pueden añadir; si la búsqueda no es [manual], solo los que no se han ofrecido antes. */
    suspend fun findings(manual: Boolean): FolderFindings {
        val (readable, unreadable) = fileDao.getAll().partition { it.title != null }
        return FolderFindings(folderBooks(readable, bookDao.getAll(), if (manual) null else postponed), unreadable.size)
    }

    fun postpone(books: List<FolderBook>) {
        postponed += books.map { it.file.hash }
    }

    suspend fun dismiss(books: List<FolderBook>) = books.forEach { fileDao.dismiss(it.file.hash) }

    private suspend fun relink(files: List<FolderFileEntity>) {
        val byHash = files.associateBy { it.hash }
        bookDao.getAll().filter { it.deletedAt == null }.forEach { book ->
            val file = byHash[book.contentHash] ?: return@forEach
            if (!bookFiles.isReadable(book.fileUri.toUri())) bookDao.updateFile(book.id, file.uri, StorageLocation.EXTERNAL)
        }
    }

    /** null si no se pudo leer ahora: se reintenta en la próxima búsqueda. */
    private suspend fun read(file: Listed, dismissed: Set<String>): FolderFileEntity? {
        val temp = File.createTempFile("folder", ".epub", context.cacheDir)
        try {
            val hash = bookFiles.copyAndHash(file.uri, temp) ?: return null
            var title: String? = null
            var authors: String? = null
            when (val opened = epubOpener.open(Uri.fromFile(temp))) {
                is EpubOpenResult.Success -> {
                    val metadata = opened.publication.metadata
                    title = metadata.title?.takeIf(String::isNotBlank)
                        ?: bookFiles.displayName(file.uri)?.removeSuffix(".epub") ?: file.uri.lastPathSegment.orEmpty()
                    authors = metadata.authors.joinToString(", ") { it.name }.ifBlank { null }
                    opened.publication.close()
                }
                else -> Log.w(TAG, "No es un EPUB legible: ${file.uri}")
            }
            return FolderFileEntity(file.uri.toString(), file.size, file.modified, hash, title, authors, dismissed = hash in dismissed)
        } finally {
            temp.delete()
        }
    }

    /** Los .epub de la carpeta y sus subcarpetas; null si alguna no se pudo leer, para no dar por desaparecido nada. */
    private fun list(treeUri: Uri): List<Listed>? {
        val found = mutableListOf<Listed>()
        val pending = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(treeUri)))
        while (pending.isNotEmpty()) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, pending.removeFirst())
            try {
                val cursor = context.contentResolver.query(children, COLUMNS, null, null, null) ?: return null
                cursor.use {
                    while (it.moveToNext()) {
                        val id = it.getString(0)
                        val name = it.getString(1).orEmpty()
                        when {
                            // Ocultos, entre ellos los que Android deja en su papelera (.trashed-…).
                            name.startsWith(".") -> Unit
                            it.getString(2) == Document.MIME_TYPE_DIR -> pending += id
                            name.endsWith(".epub", ignoreCase = true) -> found +=
                                Listed(DocumentsContract.buildDocumentUriUsingTree(treeUri, id), it.getLong(3), it.getLong(4))
                        }
                    }
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Sin permiso para leer la carpeta", e)
                return null
            } catch (e: IllegalArgumentException) {
                // Así responden algunos proveedores cuando la carpeta ya no existe.
                Log.w(TAG, "La carpeta no existe", e)
                return null
            }
        }
        return found
    }

    private companion object {
        const val TAG = "BookFolder"
        val COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )
    }
}

/**
 * Qué archivos ofrecer (V-4, V-5). El mismo contenido nunca se ofrece dos veces ni si ya está en la biblioteca.
 * [books] incluye los eliminados. [postponed] null: búsqueda manual, que también muestra lo descartado y lo eliminado.
 */
internal fun folderBooks(
    files: List<FolderFileEntity>,
    books: List<BookEntity>,
    postponed: Set<String>?,
): List<FolderBook> {
    val (deleted, active) = books.partition { it.deletedAt != null }
    val activeHashes = active.map { it.contentHash }.toSet()
    val deletedHashes = deleted.map { it.contentHash }.toSet()
    return files
        .filter { it.hash !in activeHashes }
        .distinctBy { it.hash }
        .filter { postponed == null || (!it.dismissed && it.hash !in deletedHashes && it.hash !in postponed) }
        .map { file ->
            val wasDeleted = file.hash in deletedHashes
            val similar = !wasDeleted && active.any { it.isSameWork(file.title.orEmpty(), file.authors) }
            FolderBook(file, similar, wasDeleted)
        }
        .sortedWith(compareBy(spanishCollator()) { it.file.title.orEmpty() })
}
