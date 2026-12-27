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
import java.io.InputStream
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

/**
 * `respaldos`, en la carpeta de Atril, si ya existe. [copies]: las manuales, de la más reciente a la más antigua; null si no se
 * puede leer. [automatic]: las de dentro de la app y las de la carpeta; de las que están en los dos sitios, la que lleve libros.
 */
data class BackupFolder(val uri: Uri?, val copies: List<BackupFile>?, val automatic: List<BackupFile>)

/** Lo último que pasó y el usuario aún no ha visto. */
sealed interface BackupNotice {
    /** [books]: los que lleva. [withoutFile]: si se incluyen, los que van sin su archivo porque aquí tampoco está (docs/12, L-2). */
    data class Created(val books: Int = 0, val withoutFile: Int = 0) : BackupNotice

    enum class Failure(val reason: LogReason) : BackupNotice {
        NO_SPACE(LogReason.NO_SPACE),
        TOO_BIG(LogReason.TOO_BIG),
        FOLDER_UNAVAILABLE(LogReason.FOLDER_UNAVAILABLE),
        NOT_CREATED(LogReason.OTHER),
        NOT_DELETED(LogReason.FOLDER_UNAVAILABLE),
        NOT_READ(LogReason.NOT_READ),
    }
}

/** Por qué libro va; 0 mientras se mira cuáles hay. [checking]: ya están todos y se comprueba la copia. */
data class BookProgress(val current: Int, val total: Int, val checking: Boolean = false)

/** Los libros que se pueden incluir en una copia y lo que ocupan. */
data class BooksToBackUp(val count: Int, val size: Long)

/** Las copias de `respaldos`, dentro de la carpeta de Atril (RF-BCK-004, docs/12). */
@Singleton
class BackupStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val archive: BackupArchive,
    private val files: BookFiles,
    private val settings: StorageSettings,
    private val bookDao: BookDao,
    private val log: BackupLog,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val changes = MutableStateFlow(0)

    val folder: Flow<BackupFolder> = combine(settings.folders, changes) { folders, _ ->
        val folder = folders?.backups?.also { removeUnfinished(it) }
        // Con la misma fecha, primero la de dentro: nunca pide contraseña.
        val automatic = (automaticInside() + folder?.let(::automaticIn).orEmpty())
            .sortedWith(compareByDescending<BackupFile> { it.createdAt }.thenByDescending { it.books })
            .distinctBy { it.createdAt }
        BackupFolder(folder, folder?.let { list(it, ::backupDate) }, automatic)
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
        job = scope.launch(Dispatchers.IO) {
            val now = LocalDateTime.now()
            val result = try {
                createNow(now)
            } catch (e: CancellationException) {
                log.add(LogEntry(LogEvent.CREATED, failed = true, LogReason.CANCELLED, now))
                throw e
            }
            _notice.value = result
            log.add(LogEntry(LogEvent.CREATED, result is Failure, (result as? Failure)?.reason, now, (result as? BackupNotice.Created)?.books ?: 0))
        }.apply {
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
        val deleted = deleteFile(copy)
        if (!deleted) _notice.value = Failure.NOT_DELETED
        log.add(LogEntry(LogEvent.DELETED, !deleted, if (deleted) null else Failure.NOT_DELETED.reason, copy.createdAt, copy.books))
        changes.update { it + 1 }
    }

    /** Trae [copy] a [target], para compartirla. */
    suspend fun read(copy: BackupFile, target: File): Boolean = withContext(Dispatchers.IO) {
        val failure = try {
            if (files.copyAndHash(copy.uri, target) == null) Failure.NOT_READ else null
        } catch (e: IOException) {
            Log.w(TAG, "Sin espacio para compartir la copia", e)
            Failure.NO_SPACE
        }
        if (failure != null) {
            _notice.value = failure
            log.add(LogEntry(LogEvent.SHARED, failed = true, failure.reason, copy.createdAt, copy.books))
        }
        failure == null
    }

    suspend fun shared(copy: BackupFile) = log.add(LogEntry(LogEvent.SHARED, copy = copy.createdAt, books = copy.books))

    private suspend fun createNow(now: LocalDateTime): BackupNotice {
        val folder = settings.folders.first()?.backups ?: return Failure.FOLDER_UNAVAILABLE
        return write(folder, backupName(now), settings.backupBooks.first()) { _progress.value = it }
    }

    /** Crea la copia [name] en [folder] y la comprueba. [onProgress]: solo si lleva libros. */
    internal suspend fun write(folder: Uri, name: String, withBooks: Boolean, onProgress: (BookProgress?) -> Unit = {}): BackupNotice = try {
        val all = if (withBooks) bookDao.getAll().filter { it.deletedAt == null } else emptyList()
        if (all.isNotEmpty()) onProgress(BookProgress(0, all.size))
        val books = all.mapNotNull(::epub)
        if (books.sumOf { it.size } > MAX_BOOKS_BYTES) {
            Failure.TOO_BIG
        } else {
            write(folder, name, books, settings.backupKey.first(), withoutFile = all.size - books.size, onProgress)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "No se pudo crear la copia", e)
        if (e.isOutOfSpace()) Failure.NO_SPACE else Failure.NOT_CREATED
    }

    private suspend fun write(folder: Uri, name: String, books: List<BookEpub>, key: BackupKey?, withoutFile: Int, onProgress: (BookProgress?) -> Unit): BackupNotice = try {
        val progress = if (books.isEmpty()) null else BookProgress(1, books.size)
        onProgress(progress)
        save(folder, name, books.sumOf { it.size }, onWritten = { onProgress(progress?.copy(current = books.size, checking = true)) }) {
            archive.write(it, books, key) { current -> onProgress(progress?.copy(current = current)) }
        } ?: BackupNotice.Created(books.size, withoutFile)
    } catch (e: BookUnreadable) {
        // Se movió o cambió por el camino. El manifiesto va al principio: hay que empezar otra vez, y de este van solo los datos.
        Log.w(TAG, "Un libro no se puede incluir en la copia", e)
        write(folder, name, books - e.book, key, withoutFile + 1, onProgress)
    }

    /** Las automáticas de dentro de la app: solo datos y sin contraseña, porque Android ya las aísla. */
    internal val inside = File(context.filesDir, "automatic-backups")

    internal fun automaticInside(): List<BackupFile> = inside.listFiles().orEmpty()
        .mapNotNull { file -> automaticDate(file.name)?.let { BackupFile(Uri.fromFile(file), file.name, it, file.length(), books = 0, encrypted = false) } }
        .sortedByDescending { it.createdAt }

    internal fun isInside(copy: Uri): Boolean = automaticInside().any { it.uri == copy }

    internal fun automaticIn(folder: Uri): List<BackupFile> = list(folder, ::automaticDate).orEmpty()

    internal fun deleteFile(copy: BackupFile): Boolean = files.deleteDocument(copy.uri)

    internal fun refresh() = changes.update { it + 1 }

    /** Deja [copy], de [folder], solo con sus datos (docs/12, L-9). Si algo falla, o su contraseña ya no es la de Atril, se queda como está. */
    internal suspend fun dropBooks(folder: Uri, copy: BackupFile) {
        try {
            val lock = files.open(copy.uri)?.use(BackupArchive::manifest)?.let(BackupArchive::lock)
            val key = settings.backupKey.first().takeIf { lock != null }
            if (lock != null && (key == null || !lock.opens(key))) return
            fun <T> read(action: (InputStream) -> T): T = files.open(copy.uri)?.use(action) ?: throw IOException("No se puede leer la copia")
            if (!read { BackupArchive.isIntact(BackupArchive.content(it, key)) }) return
            // Con el nombre ocupado, Android le añade un número: la anterior solo se borra con esta ya comprobada.
            if (save(folder, copy.name) { output -> read { archive.withoutBooks(it, output, key) } } == null) deleteFile(copy)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "La automática anterior se queda con sus libros", e)
        }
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
        val kept = try {
            keepIn(folder, copy, createdAt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo guardar la copia restaurada", e)
            false
        } finally {
            changes.update { it + 1 }
        }
        if (!kept) log.add(LogEntry(LogEvent.IMPORTED, failed = true, LogReason.FOLDER_UNAVAILABLE, createdAt))
        kept
    }

    private suspend fun keepIn(folder: Uri, copy: File, createdAt: LocalDateTime): Boolean {
        val hash = copy.inputStream().use(ContentHasher::hash)
        if ((list(folder, ::backupDate).orEmpty() + automaticIn(folder)).any { it.size == copy.length() && hash(it.uri) == hash }) return true
        val saved = save(folder, backupName(createdAt), copy.length()) { output -> copy.inputStream().use { it.copyTo(output) } } == null
        if (saved) log.add(LogEntry(LogEvent.IMPORTED, copy = createdAt))
        return saved
    }

    /** Las copias que se quedaron en la carpeta de antes de la 0.3.28 (docs/11, K-5). */
    suspend fun oldCopies(): List<BackupFile> = withContext(Dispatchers.IO) {
        val old = settings.oldBackupsFolder.first() ?: return@withContext emptyList()
        val current = settings.folders.first()?.backups
        // Pudo elegirse la misma carpeta: ya están en su sitio.
        if (old.authority == current?.authority && old.folderId() == current?.folderId()) emptyList() else list(old, ::backupDate).orEmpty()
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
        files.children(folder)?.filter { it.name.startsWith(PREFIX) && it.name.endsWith(PARTIAL) }?.forEach {
            files.deleteDocument(it.uri)
            val name = it.name.removeSuffix(PARTIAL)
            val automatic = automaticDate(name)
            val event = if (automatic == null) LogEvent.CREATED else LogEvent.AUTOMATIC_IN_FOLDER
            scope.launch { log.add(LogEntry(event, failed = true, LogReason.INTERRUPTED, automatic ?: backupDate(name))) }
        }
    }

    /** [dateOf]: la fecha según el nombre, o null si no es de las que se buscan. */
    private fun list(folder: Uri, dateOf: (String) -> LocalDateTime?): List<BackupFile>? = files.children(folder)
        ?.mapNotNull { child ->
            dateOf(child.name)?.let { date ->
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
private const val NAME_END = """(\d{4}-\d{2}-\d{2} \d{2}\.\d{2})( \(\d+\))?\.zip"""
private val NAME = Regex("Atril $NAME_END")
private val AUTOMATIC_NAME = Regex("Atril auto $NAME_END")

internal fun backupName(createdAt: LocalDateTime): String = "$PREFIX${NAME_DATE.format(createdAt)}.zip"

/** Otro nombre: así las manuales nunca se borran solas (docs/12, C-7). */
internal fun automaticName(createdAt: LocalDateTime): String = "${PREFIX}auto ${NAME_DATE.format(createdAt)}.zip"

/** null si [name] no es el de una copia manual de Atril: en la carpeta puede haber cualquier cosa. */
internal fun backupDate(name: String): LocalDateTime? = date(name, NAME)

/** null si [name] no es el de una automática. */
internal fun automaticDate(name: String): LocalDateTime? = date(name, AUTOMATIC_NAME)

private fun date(name: String, pattern: Regex): LocalDateTime? = pattern.matchEntire(name)?.let {
    try {
        LocalDateTime.parse(it.groupValues[1], NAME_DATE)
    } catch (_: DateTimeParseException) {
        null
    }
}
