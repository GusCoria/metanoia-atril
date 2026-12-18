package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.graphics.scale
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** El EPUB ya guardado en su ubicación definitiva. */
data class StoredBook(val uri: Uri, val location: StorageLocation)

/** Archivos propios de los libros: el EPUB en su destino y la miniatura de la portada. */
@Singleton
class BookFiles @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val booksDir = File(context.filesDir, "books")
    private val coversDir = File(context.filesDir, "covers")

    /**
     * Copia [source] (EPUB temporal ya validado) a [destination].
     * Devuelve null si la carpeta externa ya no es accesible o no se pudo escribir.
     */
    fun store(source: File, displayName: String, contentHash: String, destination: BookDestination): StoredBook? =
        when (destination) {
            BookDestination.Private -> storePrivately(source, contentHash)
            is BookDestination.ExternalFolder -> storeInFolder(source, displayName, destination.treeUri)
        }

    /** Guarda una miniatura JPEG de la portada. Devuelve su ruta, o null si no se pudo escribir. */
    fun saveCover(contentHash: String, cover: Bitmap): String? {
        val (width, height) = fitWithin(cover.width, cover.height, COVER_MAX_WIDTH, COVER_MAX_HEIGHT)
        val scaled = if (width == cover.width && height == cover.height) cover else cover.scale(width, height)
        val file = File(coversDir, "$contentHash.jpg")
        return try {
            coversDir.mkdirs()
            FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, COVER_JPEG_QUALITY, it) }
            file.absolutePath
        } catch (e: IOException) {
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
        val uri = book.fileUri.toUri()
        return when (book.storageLocation) {
            StorageLocation.PRIVATE -> {
                val file = File(requireNotNull(uri.path))
                file.delete() || !file.exists()
            }
            StorageLocation.EXTERNAL -> !alsoExternal || deleteDocument(uri)
        }
    }

    private fun storePrivately(source: File, contentHash: String): StoredBook? = try {
        booksDir.mkdirs()
        val target = source.copyTo(File(booksDir, "$contentHash.epub"), overwrite = true)
        StoredBook(Uri.fromFile(target), StorageLocation.PRIVATE)
    } catch (e: IOException) {
        Log.w(TAG, "No se pudo copiar al almacenamiento privado", e)
        null
    }

    private fun storeInFolder(source: File, displayName: String, treeUri: Uri): StoredBook? {
        val resolver = context.contentResolver
        val canWrite = resolver.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }
        if (!canWrite) return null
        var document: Uri? = null
        return try {
            val folder = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
            // Si ya existe un archivo con ese nombre, el proveedor añade un sufijo; nunca se sobrescribe.
            document = DocumentsContract.createDocument(resolver, folder, EPUB_MIME, displayName) ?: return null
            val output = resolver.openOutputStream(document) ?: throw IOException("Sin flujo de escritura")
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            StoredBook(document, StorageLocation.EXTERNAL)
        } catch (e: IOException) {
            Log.w(TAG, "No se pudo escribir en la carpeta externa", e)
            deleteQuietly(document)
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

    private fun deleteDocument(document: Uri): Boolean = try {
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
