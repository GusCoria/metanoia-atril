package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.backup.BackupNotice.Failure
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.Child
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.ContentHasher.hex
import io.github.guscoria.metanoiaatril.data.book.MoveResult
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.book.epubFileName
import io.github.guscoria.metanoiaatril.data.book.folderId
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

/** Una copia de la carpeta. [createdAt] sale del nombre: la fecha del archivo cambia al moverlo. [books]: los que lleva con su archivo. [encrypted]: tiene contraseña. */
data class BackupFile(val uri: Uri, val name: String, val createdAt: LocalDateTime, val size: Long, val books: Int, val encrypted: Boolean)

/** `respaldos`, en la carpeta de Atril, si ya existe. [copies]: de la más reciente a la más antigua; null si no se puede leer. */
data class BackupFolder(val uri: Uri?, val copies: List<BackupFile>?)

/** Lo último que pasó y el usuario aún no ha visto. */
sealed interface BackupNotice {
    /** [withoutFile]: si se incluyen los libros, los que van sin su archivo porque aquí tampoco está (docs/12, L-2). */
    data class Created(val withoutFile: Int = 0) : BackupNotice

    enum class Failure : BackupNotice { NO_SPACE, TOO_BIG, FOLDER_UNAVAILABLE, NOT_CREATED, NOT_DELETED, NOT_READ }
}

/** Por qué libro va; 0 mientras se mira cuáles hay. [checking]: ya están todos y se comprueba la copia. */
data class BookProgress(val current: Int, val total: Int, val checking: Boolean = false)

/** Los libros que se pueden incluir en una copia y lo que ocupan. */
data class BooksToBackUp(val count: Int, val size: Long)

/** Copias manuales en `respaldos`, dentro de la carpeta de Atril (RF-BCK-004, docs/12). */
@Singleton
class BackupStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val archive: BackupArchive,
    private val files: BookFiles,
    private val settings: StorageSettings,
    private val bookDao: BookDao,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val changes = MutableStateFlow(0)

    val folder: Flow<BackupFolder> = combine(settings.folders, changes) { folders, _ ->
        folders?.backups?.let(::removeUnfinished)
        BackupFolder(folders?.backups, folders?.backups?.let(::list))
    }
        .flowOn(Dispatchers.IO)

    private val _creating = MutableStateFlow(false)
    val creating: StateFlow<Boolean> = _creating.asStateFlow()

    private val _progress = MutableStateFlow<BookProgress?>(null)

    /** Al crear una copia con libros; null si no los lleva. */
    val progress: StateFlow<BookProgress?> = _progress.asStateFlow()

    val includeBooks: Flow<Boolean> = settings.backupBooks

    suspend fun setIncludeBooks(include: Boolean) = settings.setBackupBooks(include)

    val hasPassword: Flow<Boolean> = settings.backupKey.map { it != null }

    /** Para las copias que se hagan desde ahora; null: sin contraseña. Las ya hechas conservan la suya. */
    suspend fun setPassword(password: String?) = settings.setBackupKey(password?.let { withContext(Dispatchers.Default) { BackupKey.from(it) } })

    /** Solo se vuelve a calcular si cambia algún archivo: mira uno a uno todos los libros. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val books: Flow<BooksToBackUp> = bookDao.observeAll().map { books -> books.map { it.fileUri }.sorted() }.distinctUntilChanged()
        .mapLatest { uris -> uris.mapNotNull { files.size(it.toUri()) }.let { BooksToBackUp(it.size, it.sum()) } }
        .flowOn(Dispatchers.IO)

    /** Cuántos libros lleva cada copia ya mirada y si tiene contraseña: la lista se rehace a menudo y las copias no cambian. */
    private val looked = ConcurrentHashMap<Pair<Uri, Long>, Pair<Int, Boolean>>()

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
                _progress.value = null
                _creating.value = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    suspend fun delete(copy: BackupFile) = withContext(Dispatchers.IO) {
        if (!files.deleteDocument(copy.uri)) _notice.value = Failure.NOT_DELETED
        changes.update { it + 1 }
    }

    /** Trae [copy] a [target], para compartirla. */
    suspend fun read(copy: BackupFile, target: File): Boolean = withContext(Dispatchers.IO) {
        try {
            (files.copyAndHash(copy.uri, target) != null).also { if (!it) _notice.value = Failure.NOT_READ }
        } catch (e: IOException) {
            Log.w(TAG, "Sin espacio para compartir la copia", e)
            _notice.value = Failure.NO_SPACE
            false
        }
    }

    private suspend fun createNow(): BackupNotice {
        val folder = settings.folders.first()?.backups ?: return Failure.FOLDER_UNAVAILABLE
        return try {
            val key = settings.backupKey.first()
            if (!settings.backupBooks.first()) return create(folder, emptyList(), key, withoutFile = 0)
            val all = bookDao.getAll().filter { it.deletedAt == null }
            if (all.isNotEmpty()) _progress.value = BookProgress(0, all.size)
            val books = all.mapNotNull(::epub)
            if (books.sumOf { it.size } > MAX_BOOKS_BYTES) Failure.TOO_BIG else create(folder, books, key, withoutFile = all.size - books.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo crear la copia", e)
            if (e.isOutOfSpace()) Failure.NO_SPACE else Failure.NOT_CREATED
        }
    }

    private suspend fun create(folder: Uri, books: List<BookEpub>, key: BackupKey?, withoutFile: Int): BackupNotice = try {
        val progress = if (books.isEmpty()) null else BookProgress(1, books.size)
        _progress.value = progress
        save(folder, backupName(LocalDateTime.now()), books.sumOf { it.size }, onWritten = { _progress.value = progress?.copy(current = books.size, checking = true) }) {
            archive.write(it, books, key) { current -> _progress.value = progress?.copy(current = current) }
        } ?: BackupNotice.Created(withoutFile)
    } catch (e: BookUnreadable) {
        // Se movió o cambió por el camino. El manifiesto va al principio: hay que empezar otra vez, y de este van solo los datos.
        Log.w(TAG, "Un libro no se puede incluir en la copia", e)
        create(folder, books - e.book, key, withoutFile + 1)
    }

    private fun epub(book: BookEntity): BookEpub? {
        val uri = book.fileUri.toUri()
        val size = files.size(uri) ?: return null
        val name = if (book.storageLocation == StorageLocation.EXTERNAL) files.displayName(uri) else null
        return BookEpub(book.contentHash, name ?: epubFileName(book.title), size, uri)
    }

    /**
     * [write] escribe directamente en la carpeta, con otro nombre, y solo se le da el suyo tras comprobar cada byte: a medias
     * nunca parece una copia (docs/03, §5.2). [atLeast]: lo que ocupará como mínimo. null si se guardó.
     */
    private suspend fun save(folder: Uri, name: String, atLeast: Long = 0, onWritten: () -> Unit = {}, write: suspend (OutputStream) -> Unit): Failure? {
        removeUnfinished(folder)
        val partial = files.createDocument(folder, name + PARTIAL, "application/octet-stream") ?: return Failure.FOLDER_UNAVAILABLE
        var saved = false
        try {
            if (files.freeSpace(partial).let { it != null && it < atLeast }) return Failure.NO_SPACE
            val task = currentCoroutineContext()
            val digest = MessageDigest.getInstance("SHA-256")
            val output = context.contentResolver.openOutputStream(partial) ?: throw IOException("Sin flujo de escritura")
            output.use { write(DigestOutputStream(WhileActive(it, task), digest)) }
            onWritten()
            val written = digest.hex()
            val same = files.open(partial)?.use { ContentHasher.copyAndHash(it, WhileActive(ContentHasher.Nowhere, task)) } == written
            task.ensureActive()
            // shortcut: exige que la carpeta permita renombrar, como las de Android, SD y USB; si otra no puede, avisa y no deja copia.
            saved = same && DocumentsContract.renameDocument(context.contentResolver, partial, name) != null
        } finally {
            if (!saved) files.deleteDocument(partial)
        }
        return if (saved) null else Failure.NOT_CREATED
    }

    /** Un libro grande tarda: cancelar no espera a que acabe. */
    private class WhileActive(output: OutputStream, private val task: CoroutineContext) : FilterOutputStream(output) {
        override fun write(b: ByteArray, off: Int, len: Int) {
            task.ensureActive()
            out.write(b, off, len)
        }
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

    private suspend fun keepIn(folder: Uri, copy: File, createdAt: LocalDateTime): Boolean {
        val hash = copy.inputStream().use(ContentHasher::hash)
        return list(folder).orEmpty().any { it.size == copy.length() && hash(it.uri) == hash } ||
            save(folder, backupName(createdAt), copy.length()) { output -> copy.inputStream().use { it.copyTo(output) } } == null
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

    /** La carpeta ya revisada desde que se abrió la app. */
    private var cleaned: Uri? = null

    /** Lo que quedó de una copia si se cerró la app a la mitad. Una sola vez, antes de escribir la primera: no toca la que se esté creando. */
    @Synchronized
    private fun removeUnfinished(folder: Uri) {
        if (cleaned == folder) return
        cleaned = folder
        files.children(folder)?.filter { it.name.startsWith(PREFIX) && it.name.endsWith(PARTIAL) }?.forEach { files.deleteDocument(it.uri) }
    }

    private fun list(folder: Uri): List<BackupFile>? = files.children(folder)
        ?.mapNotNull { child ->
            backupDate(child.name)?.let { date ->
                val (books, encrypted) = look(child)
                BackupFile(child.uri, child.name, date, child.size, books, encrypted)
            }
        }
        ?.sortedByDescending { it.createdAt }

    private fun look(copy: Child): Pair<Int, Boolean> = looked.getOrPut(copy.uri to copy.size) {
        val manifest = files.open(copy.uri)?.use(BackupArchive::manifest)
        try {
            if (manifest == null) 0 to false else BackupArchive.bookCount(manifest) to (BackupArchive.lock(manifest) != null)
        } catch (e: JSONException) {
            Log.w(TAG, "El manifiesto de una copia no es válido", e)
            0 to false
        }
    }

    private companion object {
        const val TAG = "BackupStore"
        const val PARTIAL = ".parcial"

        // shortcut: 4 GB es lo máximo por archivo en una tarjeta FAT32 y en un ZIP normal; si alguien los pasa, partir la copia en varias.
        const val MAX_BOOKS_BYTES = 4_000_000_000L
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
