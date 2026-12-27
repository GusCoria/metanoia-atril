package io.github.guscoria.metanoiaatril.data.book

import android.content.ContentResolver
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import android.system.ErrnoException
import android.system.OsConstants
import java.io.File
import java.io.FileNotFoundException

/** La carpeta [dir] vista como la ve Android tras elegirla en el selector. No toca la del usuario. */
internal class FolderProvider(private val dir: File) : DocumentsProvider() {
    /** Cuántas veces se ha leído cada archivo. */
    val opened = sortedMapOf<String, Int>()

    /** Al copiar este archivo no queda espacio. */
    var fullAt: String? = null

    /** Se avisa al abrir cada archivo. */
    var onOpen: (String) -> Unit = {}

    val tree: Uri = DocumentsContract.buildTreeDocumentUri(AUTHORITY, ROOT)

    fun resolver(context: Context): ContentResolver {
        attachInfo(
            context,
            ProviderInfo().apply {
                authority = AUTHORITY
                exported = true
                grantUriPermissions = true
                readPermission = android.Manifest.permission.MANAGE_DOCUMENTS
                writePermission = android.Manifest.permission.MANAGE_DOCUMENTS
            },
        )
        return ContentResolver.wrap(this)
    }

    /** El archivo o la carpeta [path], p. ej. `libros/uno.epub`, con el permiso de la carpeta elegida. */
    fun uri(path: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, "$ROOT/$path")

    fun file(uri: Uri): File = file(DocumentsContract.getDocumentId(uri))

    private fun file(id: String) = if (id == ROOT) dir else File(dir, id.removePrefix("$ROOT/"))

    private fun id(file: File) = if (file == dir) ROOT else "$ROOT/${file.relativeTo(dir).invariantSeparatorsPath}"

    override fun onCreate() = true

    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(emptyArray())

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor = cursor(projection, listOf(existing(documentId)))

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
        cursor(projection, existing(parentDocumentId).listFiles().orEmpty().sorted())

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        val file = file(documentId)
        if (file.name == fullAt) throw FileNotFoundException("write failed").apply { initCause(ErrnoException("write", OsConstants.ENOSPC)) }
        onOpen(file.name)
        if (mode == "r") opened.merge(file.name, 1, Int::plus)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = existing(parentDocumentId)
        // Como Android: con el nombre ocupado, añade un número.
        val file = generateSequence(0) { it + 1 }.map { File(parent, if (it == 0) displayName else "$displayName ($it)") }.first { !it.exists() }
        check(if (mimeType == Document.MIME_TYPE_DIR) file.mkdir() else file.createNewFile())
        return id(file)
    }

    override fun deleteDocument(documentId: String) = check(existing(documentId).deleteRecursively())

    override fun renameDocument(documentId: String, displayName: String): String {
        // Como Android: con el nombre ocupado, añade un número.
        val parent = existing(documentId).parentFile
        val name = File(displayName)
        val renamed = generateSequence(0) { it + 1 }.map { File(parent, if (it == 0) displayName else "${name.nameWithoutExtension} ($it).${name.extension}") }.first { !it.exists() }
        check(existing(documentId).renameTo(renamed))
        return id(renamed)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String) = documentId.startsWith("$parentDocumentId/")

    private fun existing(id: String) = file(id).also { if (!it.exists()) throw FileNotFoundException("No existe $id") }

    private fun cursor(projection: Array<out String>?, files: List<File>) = MatrixCursor(projection ?: arrayOf(Document.COLUMN_DOCUMENT_ID)).apply {
        files.forEach { file ->
            newRow().add(Document.COLUMN_DOCUMENT_ID, id(file)).add(Document.COLUMN_DISPLAY_NAME, file.name)
                .add(Document.COLUMN_MIME_TYPE, if (file.isDirectory) Document.MIME_TYPE_DIR else BookFiles.EPUB_MIME)
                .add(Document.COLUMN_SIZE, file.length()).add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
        }
    }

    private companion object {
        const val AUTHORITY = "io.github.guscoria.metanoiaatril.test.carpeta"
        const val ROOT = "raiz"
    }
}
