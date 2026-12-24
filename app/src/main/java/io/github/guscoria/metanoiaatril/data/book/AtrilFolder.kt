package io.github.guscoria.metanoiaatril.data.book

import android.net.Uri
import android.provider.DocumentsContract
import io.github.guscoria.metanoiaatril.data.settings.AtrilFolders
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class FolderState {
    READY,

    /** Aún no se ha creado ni elegido. */
    MISSING,

    /** Se creó desde Atril, pero no se le dio permiso. */
    WITHOUT_PERMISSION,

    /** Se borró, cambió de sitio o de nombre, o se perdió el permiso. */
    LOST,
}

/** La carpeta de Atril, a la vista en el teléfono, con `libros` y `respaldos` dentro (docs/11). */
@Singleton
class AtrilFolder @Inject constructor(private val settings: StorageSettings, private val files: BookFiles) {
    // Dos comprobaciones a la vez podrían crear dos veces la misma carpeta.
    private val mutex = Mutex()

    /** Comprueba la carpeta. Si solo faltan `libros` o `respaldos`, los vuelve a crear. */
    suspend fun state(): FolderState {
        val folders = settings.folders.first()
        return when {
            folders != null && use(folders.books) -> FolderState.READY
            settings.createdFolder.first() != null -> FolderState.WITHOUT_PERMISSION
            folders == null -> FolderState.MISSING
            else -> FolderState.LOST
        }
    }

    /** Prepara la carpeta elegida, [tree], y la recuerda. false si no se puede leer o no deja crear nada dentro. */
    suspend fun use(tree: Uri): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val inside = files.children(root) ?: return@withLock false
            fun folder(name: String): Uri? =
                inside.find { it.isFolder && it.name.equals(name, ignoreCase = true) }?.uri ?: files.createFolder(root, name)
            val books = folder(BOOKS) ?: return@withLock false
            val backups = folder(BACKUPS) ?: return@withLock false
            settings.setFolders(AtrilFolders(books, backups))
            true
        }
    }

    companion object {
        const val NAME = "metanoia-atril"
        const val BOOKS = "libros"
        const val BACKUPS = "respaldos"
    }
}
