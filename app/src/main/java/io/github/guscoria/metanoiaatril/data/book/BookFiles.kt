package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteFullException
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import androidx.core.graphics.scale
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** El almacenamiento está lleno. Android lo indica con ENOSPC dentro de la IOException; SQLite, con su propia excepción. */
internal fun Throwable.isOutOfSpace(): Boolean = generateSequence(this) { it.cause }
    .any { it is SQLiteFullException || (it is ErrnoException && it.errno == OsConstants.ENOSPC) }

/** El EPUB ya guardado en su ubicación definitiva. */
data class StoredBook(val uri: Uri, val location: StorageLocation)

/** Archivos propios de los libros: el EPUB en su destino y la miniatura de la portada. */
@Singleton
class BookFiles @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val booksDir = File(context.filesDir, "books")
    private val coversDir = File(context.filesDir, "covers")

    /**
     * Copia [source] (EPUB temporal ya validado) a [destination].
     * Devuelve null si la carpeta externa ya no es accesible o no se pudo escribir. Sin espacio, lanza la IOException.
     */
    fun store(source: File, displayName: String, contentHash: String, destination: BookDestination): StoredBook? =
        when (destination) {
            BookDestination.Private -> storePrivately(source, contentHash)
            is BookDestination.ExternalFolder -> storeInFolder(source, displayName, destination.treeUri)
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
    fun isReadable(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (e: IOException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: IllegalArgumentException) {
        false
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
     * [uri] visto desde la carpeta [destination], si está dentro de ella y la app puede leerlo; si no, null.
     * Así, importar un archivo que ya está en la carpeta de libros no crea una segunda copia.
     */
    fun inside(uri: Uri, destination: BookDestination): StoredBook? {
        if (destination !is BookDestination.ExternalFolder || uri.authority != destination.treeUri.authority) return null
        if (!DocumentsContract.isDocumentUri(context, uri)) return null
        val document = DocumentsContract.buildDocumentUriUsingTree(destination.treeUri, DocumentsContract.getDocumentId(uri))
        return StoredBook(document, StorageLocation.EXTERNAL).takeIf { isReadable(document) }
    }

    /** El EPUB de [book] ya está en [destination]. */
    fun isIn(book: BookEntity, destination: BookDestination): Boolean = when (destination) {
        BookDestination.Private -> book.storageLocation == StorageLocation.PRIVATE
        is BookDestination.ExternalFolder -> {
            val uri = book.fileUri.toUri()
            book.storageLocation == StorageLocation.EXTERNAL && uri.authority == destination.treeUri.authority &&
                DocumentsContract.getTreeDocumentId(uri) == DocumentsContract.getTreeDocumentId(destination.treeUri)
        }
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

    private fun storePrivately(source: File, contentHash: String): StoredBook? {
        val target = File(booksDir, "$contentHash.epub")
        return try {
            booksDir.mkdirs()
            source.copyTo(target, overwrite = true)
            StoredBook(Uri.fromFile(target), StorageLocation.PRIVATE)
        } catch (e: IOException) {
            // Una copia a medias solo ocuparía el poco espacio que quede.
            target.delete()
            if (e.isOutOfSpace()) throw e
            Log.w(TAG, "No se pudo copiar al almacenamiento privado", e)
            null
        }
    }

    private fun storeInFolder(source: File, displayName: String, treeUri: Uri): StoredBook? =
        copyToFolder(source, displayName, EPUB_MIME, treeUri)?.let { StoredBook(it, StorageLocation.EXTERNAL) }

    /**
     * Copia [source] a la carpeta [treeUri] y devuelve el documento creado; null si la carpeta ya no es accesible o no se
     * pudo escribir. Sin espacio, lanza la IOException.
     */
    fun copyToFolder(source: File, displayName: String, mime: String, treeUri: Uri): Uri? {
        val resolver = context.contentResolver
        val canWrite = resolver.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }
        if (!canWrite) return null
        var document: Uri? = null
        return try {
            val folder = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
            // Si ya existe un archivo con ese nombre, el proveedor añade un sufijo; nunca se sobrescribe.
            document = DocumentsContract.createDocument(resolver, folder, mime, displayName) ?: return null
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
        private const val COVER_MAX_WIDTH = 400
        private const val COVER_MAX_HEIGHT = 600
        private const val COVER_JPEG_QUALITY = 85
    }
}
