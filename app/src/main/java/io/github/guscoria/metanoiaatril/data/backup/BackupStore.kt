package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Una copia de la carpeta. [createdAt] sale del nombre: la fecha del archivo cambia al moverlo. */
data class BackupFile(val uri: Uri, val name: String, val createdAt: LocalDateTime, val size: Long)

/** La carpeta de las copias, si se ha elegido. [copies]: de la más reciente a la más antigua; null si no se puede leer. */
data class BackupFolder(val uri: Uri?, val copies: List<BackupFile>?)

/** Lo último que pasó y el usuario aún no ha visto. */
enum class BackupNotice { CREATED, NO_SPACE, FOLDER_UNAVAILABLE, NOT_CREATED, NOT_DELETED, NOT_READ }

/** Copias manuales en la carpeta que elija el usuario (RF-BCK-004, docs/12). */
@Singleton
class BackupStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val archive: BackupArchive,
    private val files: BookFiles,
    private val settings: StorageSettings,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val changes = MutableStateFlow(0)

    val folder: Flow<BackupFolder> = combine(settings.backupFolder, changes) { uri, _ -> BackupFolder(uri, uri?.let(::list)) }
        .flowOn(Dispatchers.IO)

    private val _creating = MutableStateFlow(false)
    val creating: StateFlow<Boolean> = _creating.asStateFlow()

    private val _notice = MutableStateFlow<BackupNotice?>(null)
    val notice: StateFlow<BackupNotice?> = _notice.asStateFlow()

    private var job: Job? = null

    suspend fun setFolder(uri: Uri) = settings.setBackupFolder(uri)

    fun dismissNotice() {
        _notice.value = null
    }

    /** En el ámbito de la app: salir de la pantalla no la interrumpe. */
    fun create() {
        if (!_creating.compareAndSet(expect = false, update = true)) return
        job = scope.launch(Dispatchers.IO) { _notice.value = createNow() }.apply {
            invokeOnCompletion {
                changes.update { it + 1 }
                _creating.value = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    suspend fun delete(copy: BackupFile) = withContext(Dispatchers.IO) {
        if (!files.deleteDocument(copy.uri)) _notice.value = BackupNotice.NOT_DELETED
        changes.update { it + 1 }
    }

    /** Trae [copy] a [target], para compartirla. */
    suspend fun read(copy: BackupFile, target: File): Boolean = withContext(Dispatchers.IO) {
        try {
            (files.copyAndHash(copy.uri, target) != null).also { if (!it) _notice.value = BackupNotice.NOT_READ }
        } catch (e: IOException) {
            Log.w(TAG, "Sin espacio para compartir la copia", e)
            _notice.value = BackupNotice.NO_SPACE
            false
        }
    }

    private suspend fun createNow(): BackupNotice {
        val folder = settings.backupFolder.first() ?: return BackupNotice.FOLDER_UNAVAILABLE
        val copy = File(context.cacheDir, "backup.zip")
        return try {
            archive.write(copy)
            check(BackupArchive.isIntact(copy)) { "La copia recién escrita no está completa" }
            // Hasta aquí se puede cancelar sin dejar nada en la carpeta.
            currentCoroutineContext().ensureActive()
            save(copy, folder)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo crear la copia", e)
            if (e.isOutOfSpace()) BackupNotice.NO_SPACE else BackupNotice.NOT_CREATED
        } finally {
            copy.delete()
        }
    }

    /** Se escribe con otro nombre y solo se le da el suyo tras comprobarla: a medias nunca parece una copia (docs/03, §5.2). */
    private fun save(copy: File, folder: Uri): BackupNotice {
        children(folder)?.filter { it.name.startsWith(PREFIX) && it.name.endsWith(PARTIAL) }?.forEach { files.deleteDocument(it.uri) }
        val name = backupName(LocalDateTime.now())
        val partial = files.copyToFolder(copy, name + PARTIAL, "application/octet-stream", folder) ?: return BackupNotice.FOLDER_UNAVAILABLE
        var saved = false
        try {
            val same = context.contentResolver.openInputStream(partial)?.use(ContentHasher::hash) == copy.inputStream().use(ContentHasher::hash)
            // shortcut: exige que la carpeta permita renombrar, como las de Android, SD y USB; si otra no puede, avisa y no deja copia.
            saved = same && DocumentsContract.renameDocument(context.contentResolver, partial, name) != null
        } finally {
            if (!saved) files.deleteDocument(partial)
        }
        return if (saved) BackupNotice.CREATED else BackupNotice.NOT_CREATED
    }

    private fun list(folder: Uri): List<BackupFile>? = children(folder)
        ?.mapNotNull { child -> backupDate(child.name)?.let { BackupFile(child.uri, child.name, it, child.size) } }
        ?.sortedByDescending { it.createdAt }

    private class Child(val uri: Uri, val name: String, val size: Long)

    /** null si la carpeta ya no existe o se perdió el permiso. */
    private fun children(folder: Uri): List<Child>? = try {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        context.contentResolver.query(uri, COLUMNS, null, null, null)?.use {
            buildList {
                while (it.moveToNext()) {
                    add(Child(DocumentsContract.buildDocumentUriUsingTree(folder, it.getString(0)), it.getString(1).orEmpty(), it.getLong(2)))
                }
            }
        }
    } catch (e: SecurityException) {
        Log.w(TAG, "Sin permiso para leer la carpeta de copias", e)
        null
    } catch (e: IllegalArgumentException) {
        // Así responden algunos proveedores cuando la carpeta ya no existe.
        Log.w(TAG, "La carpeta de copias no existe", e)
        null
    }

    private companion object {
        const val TAG = "BackupStore"
        const val PARTIAL = ".parcial"
        val COLUMNS = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE)
    }
}

private const val PREFIX = "Atril "

// Sin dos puntos: las tarjetas SD no los admiten en los nombres.
private val NAME_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm")
private val NAME = Regex("""Atril (\d{4}-\d{2}-\d{2} \d{2}\.\d{2})( \(\d+\))?\.zip""")

internal fun backupName(createdAt: LocalDateTime): String = "$PREFIX${NAME_DATE.format(createdAt)}.zip"

/** null si [name] no es el de una copia de Atril: en la carpeta puede haber cualquier cosa. */
internal fun backupDate(name: String): LocalDateTime? = NAME.matchEntire(name)?.let {
    try {
        LocalDateTime.parse(it.groupValues[1], NAME_DATE)
    } catch (_: DateTimeParseException) {
        null
    }
}
