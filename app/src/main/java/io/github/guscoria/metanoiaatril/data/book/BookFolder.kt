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
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Un libro de la carpeta que se puede añadir. Los [similar], [deleted] y descartados salen sin marcar (V-4, V-5). */
data class FolderBook(val file: FolderFileEntity, val similar: Boolean, val deleted: Boolean) {
    val suggested get() = !similar && !deleted && !file.dismissed
}

/** [unreadable]: archivos .epub que no se pudieron leer como EPUB. [linked]: libros que han recuperado su archivo. */
data class FolderFindings(val books: List<FolderBook>, val unreadable: Int, val linked: Int)

/**
 * Busca libros nuevos en `libros`, la carpeta de Atril (docs/11, etapa 7 y K-2), sin copiarlos ni modificarlos. También vuelve a
 * enlazar los libros cuyo archivo se renombró o se movió dentro de la carpeta (V-6) y anota en [missing] los que no lo tienen.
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
    private class Listed(val uri: Uri, val name: String, val size: Long, val modified: Long)

    /** Archivos que faltan, también los de fuera de `libros`. */
    val missing: StateFlow<Set<String>> = bookFiles.missing

    /** "Ahora no": no se vuelve a preguntar sola por ellos hasta reiniciar la app. */
    private val postponed = mutableSetOf<String>()

    /**
     * Pone al día lo que se sabe de la carpeta y devuelve cuántos libros han recuperado su archivo; null si hay una carpeta
     * elegida y no se puede leer. [onProgress] solo se llama si hay trabajo: archivos nuevos o cambiados, que se leen
     * enteros, o archivos ya leídos de un libro que perdió el suyo. Sin espacio, lanza la excepción (isOutOfSpace).
     */
    suspend fun refresh(onProgress: (current: Int, total: Int) -> Unit): Int? = withContext(Dispatchers.IO) {
        val folder = storageSettings.folders.first()?.books
        val listed = if (folder == null) emptyList() else list(folder)
        if (listed == null) {
            // Sin poder leer la carpeta no se sabe cuáles faltan: solo se dice que falta la carpeta.
            bookFiles.setMissing(emptySet())
            return@withContext null
        }
        val books = bookDao.getAll().filter { it.deletedAt == null }
        // Los de `libros` ya están en la lista: solo se comprueban uno a uno los demás.
        val present = listed.mapTo(HashSet()) { it.uri.toString() }
        val lost = books.filter { it.fileUri !in present && it.isLost() }
        bookFiles.setMissing(lost.filter { it.hasFile }.mapTo(HashSet()) { it.fileUri })
        if (folder == null) return@withContext 0
        val lostHashes = lost.mapTo(HashSet()) { it.contentHash }
        val inUse = books.mapTo(HashSet()) { it.fileUri }
        val files = listed.filter { it.uri.toString() !in inUse }
        val known = fileDao.getAll()
        val byUri = known.associateBy { it.uri }
        val dismissed = known.filter { it.dismissed }.map { it.hash }.toSet()
        fun cached(file: Listed) = byUri[file.uri.toString()]?.takeIf { it.size == file.size && it.modified == file.modified }
        val pending = files.filter { file -> cached(file)?.let { it.hash in lostHashes } ?: true }.toSet()
        var current = 0
        var linked = 0
        /** Si [hash] es de un libro que perdió su archivo, le pone [file]. [readable]: dónde leer la portada. */
        suspend fun link(hash: String, file: Listed, readable: Uri): Boolean {
            val book = bookDao.findByHash(hash)?.takeIf { it.deletedAt == null && it.isLost() } ?: return false
            // Un libro que vino de una copia de seguridad tampoco tiene portada (docs/12).
            val cover = if (book.coverPath == null) epubOpener.cover(readable)?.let { bookFiles.saveCover(hash, it) } else null
            bookDao.updateFile(book.id, file.uri.toString(), StorageLocation.EXTERNAL)
            if (cover != null) bookDao.setCover(book.id, cover)
            linked++
            return true
        }
        // Se vincula y se guarda uno a uno: se va viendo en la biblioteca y, si se interrumpe, continúa donde iba.
        val seen = files.mapNotNull { file ->
            ensureActive()
            val read = cached(file)
            if (file !in pending) return@mapNotNull read
            onProgress(++current, pending.size)
            if (read != null) return@mapNotNull read.takeUnless { link(it.hash, file, file.uri) }
            read(file, dismissed) { hash, copy -> link(hash, file, copy) }?.also { fileDao.save(it) }
        }
        // Solo se escribe si cambió algo: esta búsqueda se repite cada vez que se ve la biblioteca.
        if (pending.isNotEmpty() || seen.size != known.size) fileDao.replaceAll(seen)
        linked
    }

    /** El libro ya no se puede abrir: su archivo se renombró, se movió o se quedó en otro teléfono. */
    private fun BookEntity.isLost(): Boolean {
        if (!hasFile) return true
        val file = fileUri.toUri()
        // Preguntar por él cuesta menos de la mitad que abrirlo: con cientos de libros fuera de `libros` se nota.
        val exists = storageLocation == StorageLocation.EXTERNAL && bookFiles.displayName(file) != null
        return !exists && !bookFiles.isReadable(file)
    }

    /** Libros que se pueden añadir; si la búsqueda no es [manual], solo los que no se han ofrecido antes. */
    suspend fun findings(manual: Boolean, linked: Int): FolderFindings {
        val (readable, unreadable) = fileDao.getAll().partition { it.title != null }
        return FolderFindings(folderBooks(readable, bookDao.getAll(), if (manual) null else postponed), unreadable.size, linked)
    }

    fun postpone(books: List<FolderBook>) {
        postponed += books.map { it.file.hash }
    }

    suspend fun dismiss(books: List<FolderBook>) = books.forEach { fileDao.dismiss(it.file.hash) }

    /**
     * null si [link], que recibe la huella y la copia temporal, lo unió a un libro, o si no se pudo leer ahora: se reintenta
     * en la próxima búsqueda.
     */
    private suspend fun read(file: Listed, dismissed: Set<String>, link: suspend (hash: String, copy: Uri) -> Boolean): FolderFileEntity? {
        val temp = bookFiles.tempFile()
        try {
            val hash = bookFiles.copyAndHash(file.uri, temp) ?: return null
            if (link(hash, Uri.fromFile(temp))) return null
            var title: String? = null
            var authors: String? = null
            when (val opened = epubOpener.open(Uri.fromFile(temp))) {
                is EpubOpenResult.Success -> {
                    val metadata = opened.publication.metadata
                    title = metadata.title?.takeIf(String::isNotBlank) ?: file.name.removeSuffix(".epub")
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
    private fun list(folder: Uri): List<Listed>? {
        val found = mutableListOf<Listed>()
        val pending = ArrayDeque(listOf(folder.folderId()))
        while (pending.isNotEmpty()) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, pending.removeFirst())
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
                                Listed(DocumentsContract.buildDocumentUriUsingTree(folder, id), name, it.getLong(3), it.getLong(4))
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
