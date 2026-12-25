package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.MoveResult
import io.github.guscoria.metanoiaatril.data.book.folderId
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

/** `respaldos`, en la carpeta de Atril, si ya existe. [copies]: de la más reciente a la más antigua; null si no se puede leer. */
data class BackupFolder(val uri: Uri?, val copies: List<BackupFile>?)

/** Lo último que pasó y el usuario aún no ha visto. */
enum class BackupNotice { CREATED, NO_SPACE, FOLDER_UNAVAILABLE, NOT_CREATED, NOT_DELETED, NOT_READ }

/** Copias manuales en `respaldos`, dentro de la carpeta de Atril (RF-BCK-004, docs/12). */
@Singleton
class BackupStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val archive: BackupArchive,
    private val files: BookFiles,
    private val settings: StorageSettings,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val changes = MutableStateFlow(0)

    val folder: Flow<BackupFolder> = combine(settings.folders, changes) { folders, _ -> BackupFolder(folders?.backups, folders?.backups?.let(::list)) }
        .flowOn(Dispatchers.IO)

    private val _creating = MutableStateFlow(false)
    val creating: StateFlow<Boolean> = _creating.asStateFlow()

    private val _notice = MutableStateFlow<BackupNotice?>(null)
    val notice: StateFlow<BackupNotice?> = _notice.asStateFlow()

    private var job: Job? = null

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
        val folder = settings.folders.first()?.backups ?: return BackupNotice.FOLDER_UNAVAILABLE
        val copy = File(context.cacheDir, "backup.zip")
        return try {
            archive.write(copy)
            check(BackupArchive.isIntact(copy)) { "La copia recién escrita no está completa" }
            // Hasta aquí se puede cancelar sin dejar nada en la carpeta.
            currentCoroutineContext().ensureActive()
            save(copy, folder, backupName(LocalDateTime.now()))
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
    private fun save(copy: File, folder: Uri, name: String): BackupNotice {
        files.children(folder)?.filter { it.name.startsWith(PREFIX) && it.name.endsWith(PARTIAL) }?.forEach { files.deleteDocument(it.uri) }
        val partial = files.copyToFolder(copy, name + PARTIAL, "application/octet-stream", folder) ?: return BackupNotice.FOLDER_UNAVAILABLE
        var saved = false
        try {
            val same = hash(partial) == copy.inputStream().use(ContentHasher::hash)
            // shortcut: exige que la carpeta permita renombrar, como las de Android, SD y USB; si otra no puede, avisa y no deja copia.
            saved = same && DocumentsContract.renameDocument(context.contentResolver, partial, name) != null
        } finally {
            if (!saved) files.deleteDocument(partial)
        }
        return if (saved) BackupNotice.CREATED else BackupNotice.NOT_CREATED
    }

    /**
     * Guarda también en `respaldos` una copia que se ha restaurado desde otro sitio, si no estaba (docs/11, K-4).
     * false si no se pudo. Sin carpeta de Atril no hay dónde guardarla, y no es un fallo.
     */
    suspend fun keep(copy: File, createdAt: LocalDateTime): Boolean = withContext(Dispatchers.IO) {
        val folder = settings.folders.first()?.backups ?: return@withContext true
        try {
            keepIn(folder, copy, createdAt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo guardar la copia restaurada", e)
            false
        } finally {
            changes.update { it + 1 }
        }
    }

    private fun keepIn(folder: Uri, copy: File, createdAt: LocalDateTime): Boolean {
        val hash = copy.inputStream().use(ContentHasher::hash)
        return list(folder).orEmpty().any { it.size == copy.length() && hash(it.uri) == hash } ||
            save(copy, folder, backupName(createdAt)) == BackupNotice.CREATED
    }

    /** Las copias que se quedaron en la carpeta de antes de la 0.3.28 (docs/11, K-5). */
    suspend fun oldCopies(): List<BackupFile> = withContext(Dispatchers.IO) {
        val old = settings.oldBackupsFolder.first() ?: return@withContext emptyList()
        val current = settings.folders.first()?.backups
        // Pudo elegirse la misma carpeta: ya están en su sitio.
        if (old.authority == current?.authority && old.folderId() == current?.folderId()) emptyList() else list(old).orEmpty()
    }

    /** Pasa [copy] a `respaldos`. La anterior solo se borra con la nueva comprobada. */
    suspend fun moveHere(copy: BackupFile): MoveResult = withContext(Dispatchers.IO) {
        val folder = settings.folders.first()?.backups ?: return@withContext MoveResult.DESTINATION_FAILED
        val temp = File(context.cacheDir, "backup-move.zip")
        try {
            if (files.copyAndHash(copy.uri, temp) == null) return@withContext MoveResult.SOURCE_UNAVAILABLE
            when {
                !keepIn(folder, temp, copy.createdAt) -> MoveResult.DESTINATION_FAILED
                files.deleteDocument(copy.uri) -> MoveResult.MOVED
                else -> MoveResult.OLD_FILE_LEFT
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo mover la copia", e)
            if (e.isOutOfSpace()) MoveResult.NO_SPACE else MoveResult.DESTINATION_FAILED
        } finally {
            temp.delete()
            changes.update { it + 1 }
        }
    }

    private fun hash(uri: Uri): String? = context.contentResolver.openInputStream(uri)?.use(ContentHasher::hash)

    private fun list(folder: Uri): List<BackupFile>? = files.children(folder)
        ?.mapNotNull { child -> backupDate(child.name)?.let { BackupFile(child.uri, child.name, it, child.size) } }
        ?.sortedByDescending { it.createdAt }

    private companion object {
        const val TAG = "BackupStore"
        const val PARTIAL = ".parcial"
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
