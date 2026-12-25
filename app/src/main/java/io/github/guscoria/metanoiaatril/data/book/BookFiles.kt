package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteFullException
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import androidx.core.graphics.scale
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** El almacenamiento está lleno. Android lo indica con ENOSPC dentro de la IOException; SQLite, con su propia excepción. */
internal fun Throwable.isOutOfSpace(): Boolean = generateSequence(this) { it.cause }
    .any { it is SQLiteFullException || (it is ErrnoException && it.errno == OsConstants.ENOSPC) }

/** El EPUB ya guardado en su ubicación definitiva. */
data class StoredBook(val uri: Uri, val location: StorageLocation)

/** Un archivo o una carpeta de dentro de otra. */
class Child(val uri: Uri, val name: String, val size: Long, val isFolder: Boolean)

/** El documento de una carpeta: la que se eligió en el selector o una de dentro (`…/tree/elegida/document/esta`). */
internal fun Uri.folderId(): String =
    if (DocumentsContract.isTreeUri(this) && pathSegments.size > 2) DocumentsContract.getDocumentId(this) else DocumentsContract.getTreeDocumentId(this)

/** Archivos propios de los libros: el EPUB en su destino y la miniatura de la portada. */
@Singleton
class BookFiles @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val coversDir = File(context.filesDir, "covers")

    private val _missing = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Archivos de libros de la biblioteca que no estaban en la última revisión (docs/11, etapa 2 de la carpeta). No se guarda:
     * cada revisión lo calcula otra vez, así que una marca equivocada no se queda.
     */
    val missing: StateFlow<Set<String>> = _missing.asStateFlow()

    fun setMissing(files: Set<String>) {
        _missing.value = files
        // Alguno pudo llegar mientras se revisaba. Se mira con la marca ya puesta: los que se guarden después la quitan ellos.
        files.filter { isReadable(it.toUri()) }.forEach(::found)
    }

    private fun found(file: String) = _missing.update { it - file }

    /**
     * Copia [source] (EPUB temporal ya validado) a [folder].
     * Devuelve null si la carpeta ya no es accesible o no se pudo escribir. Sin espacio, lanza la IOException.
     */
    fun store(source: File, displayName: String, folder: Uri): StoredBook? =
        copyToFolder(source, displayName, EPUB_MIME, folder)?.let {
            // Puede tener el mismo nombre, y la misma dirección, que el que faltaba.
            found(it.toString())
            StoredBook(it, StorageLocation.EXTERNAL)
        }

    /**
     * Dónde dejar una copia de paso. No existe hasta que se escribe en él: sin espacio, File.createTempFile falla sin decir
     * que es por eso, y no se podría avisar.
     */
    fun tempFile() = File(context.cacheDir, "${UUID.randomUUID()}.epub")

    /** Copia [uri] a [target] y devuelve su SHA-256, o null si no se pudo leer. Sin espacio, lanza la IOException. */
    fun copyAndHash(uri: Uri, target: File): String? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> ContentHasher.copyAndHash(input, output) }
        }
    } catch (e: IOException) {
        if (e.isOutOfSpace()) throw e
        Log.w(TAG, "No se pudo leer $uri", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Sin permiso para leer $uri", e)
        null
    } catch (e: IllegalArgumentException) {
        // Algunos proveedores responden así cuando el documento ya no existe.
        Log.w(TAG, "No existe $uri", e)
        null
    }

    /** El archivo sigue existiendo y la app conserva el permiso para leerlo. */
    fun isReadable(uri: Uri): Boolean = open(uri)?.use { true } ?: false

    /** null si ya no existe o se perdió el permiso. */
    fun open(uri: Uri): InputStream? = orNull { context.contentResolver.openInputStream(uri) }

    /** Cuánto ocupa; null si no se puede leer. */
    fun size(uri: Uri): Long? {
        val size = orNull { context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } }
        // Algunos proveedores no lo saben: hay que leerlo.
        return if (size != null && size < 0) orNull { open(uri)?.use { it.copyTo(ContentHasher.Nowhere) } } else size
    }

    /** Lo que queda libre donde está [document]; null si su proveedor no lo dice. */
    fun freeSpace(document: Uri): Long? = try {
        orNull { context.contentResolver.openFileDescriptor(document, "rw")?.use { file -> Os.fstatvfs(file.fileDescriptor).run { f_bavail * f_frsize } } }
    } catch (e: ErrnoException) {
        Log.w(TAG, "No se sabe cuánto espacio queda", e)
        null
    }

    private inline fun <T> orNull(read: () -> T?): T? = try {
        read()
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        // Algunos proveedores responden así cuando el documento ya no existe.
        null
    }

    /** Nombre visible del archivo; null si su proveedor no lo da. */
    fun displayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        // Así responden algunos proveedores cuando el documento ya no existe; quien importa lo verá como ilegible.
        null
    }

    /**
     * [uri] visto desde la carpeta [folder], si está dentro de ella y la app puede leerlo; si no, null.
     * Así, importar un archivo que ya está en la carpeta de libros no crea una segunda copia.
     */
    fun inside(uri: Uri, folder: Uri): StoredBook? {
        if (uri.authority != folder.authority || !DocumentsContract.isDocumentUri(context, uri)) return null
        val document = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getDocumentId(uri))
        if (!contains(folder, document) || !isReadable(document)) return null
        found(document.toString())
        return StoredBook(document, StorageLocation.EXTERNAL)
    }

    /** El EPUB de [book] ya está en [folder] o en una de sus subcarpetas. */
    fun isIn(book: BookEntity, folder: Uri): Boolean =
        book.storageLocation == StorageLocation.EXTERNAL && contains(folder, book.fileUri.toUri())

    private fun contains(folder: Uri, document: Uri): Boolean = folder.authority == document.authority && try {
        DocumentsContract.isChildDocument(context.contentResolver, folder.asDocument(), document)
    } catch (e: FileNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: IllegalArgumentException) {
        // Así responden algunos proveedores cuando el archivo o la carpeta ya no existen.
        false
    }

    private fun Uri.asDocument(): Uri = DocumentsContract.buildDocumentUriUsingTree(this, folderId())

    /** Lo que hay en [folder], sin entrar en sus subcarpetas; null si ya no existe o se perdió el permiso. */
    fun children(folder: Uri): List<Child>? = try {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(folder, folder.folderId())
        context.contentResolver.query(uri, CHILD_COLUMNS, null, null, null)?.use {
            buildList {
                while (it.moveToNext()) {
                    val document = DocumentsContract.buildDocumentUriUsingTree(folder, it.getString(0))
                    add(Child(document, it.getString(1).orEmpty(), it.getLong(2), it.getString(3) == Document.MIME_TYPE_DIR))
                }
            }
        }
    } catch (e: SecurityException) {
        Log.w(TAG, "Sin permiso para leer la carpeta", e)
        null
    } catch (e: IllegalArgumentException) {
        // Así responden algunos proveedores cuando la carpeta ya no existe.
        Log.w(TAG, "La carpeta no existe", e)
        null
    }

    /** Guarda una miniatura JPEG de la portada. Devuelve su ruta, o null si no se pudo escribir. Sin espacio, lanza la IOException. */
    fun saveCover(contentHash: String, cover: Bitmap): String? {
        val (width, height) = fitWithin(cover.width, cover.height, COVER_MAX_WIDTH, COVER_MAX_HEIGHT)
        val scaled = if (width == cover.width && height == cover.height) cover else cover.scale(width, height)
        val file = File(coversDir, "$contentHash.jpg")
        return try {
            coversDir.mkdirs()
            // Primero en memoria: compress se calla los fallos de escritura y, sin espacio, la portada quedaría cortada.
            file.writeBytes(ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, COVER_JPEG_QUALITY, it) }.toByteArray())
            file.absolutePath
        } catch (e: IOException) {
            file.delete()
            if (e.isOutOfSpace()) throw e
            Log.w(TAG, "No se pudo guardar la portada", e)
            null
        }
    }

    /**
     * Borra la portada y el EPUB de [book]. El de una carpeta externa es del usuario: solo con [alsoExternal] (docs/11, E-2).
     * Devuelve false si había que borrar el EPUB y no se pudo.
     */
    fun delete(book: BookEntity, alsoExternal: Boolean): Boolean {
        book.coverPath?.let { File(it).delete() }
        if (book.storageLocation == StorageLocation.EXTERNAL && !alsoExternal) return true
        return deleteEpub(StoredBook(book.fileUri.toUri(), book.storageLocation))
    }

    /** Devuelve false si no se pudo borrar. */
    fun deleteEpub(stored: StoredBook): Boolean = when (stored.location) {
        StorageLocation.PRIVATE -> {
            val file = File(requireNotNull(stored.uri.path))
            file.delete() || !file.exists()
        }
        StorageLocation.EXTERNAL -> deleteDocument(stored.uri)
    }

    /** Crea la carpeta [name] dentro de [parent]; null si no se pudo. */
    fun createFolder(parent: Uri, name: String): Uri? = createDocument(parent, name, Document.MIME_TYPE_DIR)

    /** Crea [name], vacío, dentro de [parent]; null si no se pudo. */
    fun createDocument(parent: Uri, name: String, mime: String): Uri? = try {
        DocumentsContract.createDocument(context.contentResolver, parent.asDocument(), mime, name)
    } catch (e: IOException) {
        Log.w(TAG, "No se pudo crear $name", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Sin permiso para crear $name", e)
        null
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "No se pudo crear $name", e)
        null
    } catch (e: IllegalStateException) {
        // Así responde Android cuando no puede crearla en el disco.
        Log.w(TAG, "No se pudo crear $name", e)
        null
    } catch (e: UnsupportedOperationException) {
        Log.w(TAG, "El proveedor no permite crear $name", e)
        null
    }

    /**
     * Copia [source] a [folder] y devuelve el documento creado; null si la carpeta ya no es accesible o no se pudo
     * escribir. Sin espacio, lanza la IOException.
     */
    fun copyToFolder(source: File, displayName: String, mime: String, folder: Uri): Uri? {
        val resolver = context.contentResolver
        var document: Uri? = null
        return try {
            // Si ya existe un archivo con ese nombre, el proveedor añade un sufijo; nunca se sobrescribe.
            document = DocumentsContract.createDocument(resolver, folder.asDocument(), mime, displayName) ?: return null
            val output = resolver.openOutputStream(document) ?: throw IOException("Sin flujo de escritura")
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            document
        } catch (e: IOException) {
            deleteQuietly(document)
            if (e.isOutOfSpace()) throw e
            Log.w(TAG, "No se pudo escribir en la carpeta externa", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Sin permiso sobre la carpeta externa", e)
            deleteQuietly(document)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Carpeta externa no válida", e)
            deleteQuietly(document)
            null
        }
    }

    /** Elimina un documento a medio escribir para no dejar archivos incompletos en la carpeta del usuario. */
    private fun deleteQuietly(document: Uri?) {
        if (document != null) deleteDocument(document)
    }

    /** Devuelve false si no se pudo borrar. */
    fun deleteDocument(document: Uri): Boolean = try {
        DocumentsContract.deleteDocument(context.contentResolver, document)
    } catch (e: IOException) {
        Log.w(TAG, "No se pudo eliminar el documento $document", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "No se pudo eliminar el documento $document", e)
        false
    } catch (e: IllegalArgumentException) {
        // Algunos proveedores responden así cuando el archivo o la carpeta ya no existen.
        Log.w(TAG, "No se pudo eliminar el documento $document", e)
        false
    } catch (e: UnsupportedOperationException) {
        Log.w(TAG, "El proveedor no permite eliminar $document", e)
        false
    }

    companion object {
        const val EPUB_MIME = "application/epub+zip"
        const val TREE_PERMISSIONS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        private const val TAG = "BookFiles"
        private val CHILD_COLUMNS =
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE, Document.COLUMN_MIME_TYPE)
        private const val COVER_MAX_WIDTH = 400
        private const val COVER_MAX_HEIGHT = 600
        private const val COVER_JPEG_QUALITY = 85
    }
}
