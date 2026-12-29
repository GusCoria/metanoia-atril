package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.BookFolder
import io.github.guscoria.metanoiaatril.data.book.BookImporter
import io.github.guscoria.metanoiaatril.data.book.BookMover
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.epubFileName
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.Snapshot
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryStore.Companion.DICTIONARIES
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryStore.Companion.bookLanguagesOf
import io.github.guscoria.metanoiaatril.data.dictionary.dictionariesOf
import io.github.guscoria.metanoiaatril.data.dictionary.toJson
import io.github.guscoria.metanoiaatril.data.dictionary.union
import io.github.guscoria.metanoiaatril.data.dictionary.withFiles
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.font.fontExtension
import io.github.guscoria.metanoiaatril.data.font.fontsDir
import io.github.guscoria.metanoiaatril.data.font.isFont
import io.github.guscoria.metanoiaatril.data.highlight.HighlightRepository
import io.github.guscoria.metanoiaatril.data.highlight.HighlightRepository.Companion.OWN_COLORS
import io.github.guscoria.metanoiaatril.data.highlight.mergedOwnColors
import io.github.guscoria.metanoiaatril.data.settings.LibrarySettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Una copia comprobada y leída, a la espera de lo que decida el usuario. [here]: lo que había en Atril al abrirla. */
class OpenedBackup internal constructor(
    val createdAt: LocalDateTime,
    val data: Snapshot,
    val here: Snapshot,
    /** Los que lleva con su archivo. */
    val books: List<BookEpub>,
    /** Las huellas de los libros de la biblioteca que ya tienen aquí su archivo. Vacío si la copia no lleva libros. */
    val present: Set<String>,
    internal val uri: Uri,
    /** Con la que se abre; null si no tiene contraseña. */
    internal val key: BackupKey?,
    internal val fonts: List<File>,
    internal val settings: Preferences,
    internal val readerSettings: ReaderSettings,
) {
    val fontCount get() = fonts.size
}

/** Lo último que pasó y el usuario aún no ha visto. */
sealed interface RestoreNotice {
    /**
     * [unavailable]: libros de la biblioteca que no tienen su EPUB. [kept]: la copia está en `respaldos` (docs/11, K-4).
     * [books]: los que recuperaron su archivo; [stopped]: por qué no siguió con los demás.
     */
    data class Restored(val unavailable: Int, val kept: Boolean = true, val books: Int = 0, val stopped: BooksStopped? = null) : RestoreNotice

    data object Undone : RestoreNotice

    /** La copia de [uri] tiene contraseña y no es la de este Atril. [wrong]: la que se escribió no la abre. */
    data class Locked(val uri: Uri, val wrong: Boolean) : RestoreNotice

    enum class Failure(val reason: LogReason) : RestoreNotice {
        NOT_READ(LogReason.NOT_READ),
        NOT_VALID(LogReason.NOT_VALID),
        NEWER(LogReason.NEWER),
        NO_SPACE(LogReason.NO_SPACE),
        NOT_RESTORED(LogReason.OTHER),
    }
}

/** Por qué se dejaron de guardar los libros de una copia. Los datos ya estaban restaurados (docs/12, L-5). */
enum class BooksStopped(val reason: LogReason) {
    CANCELLED(LogReason.CANCELLED),
    NO_SPACE(LogReason.NO_SPACE),
    FOLDER_UNAVAILABLE(LogReason.FOLDER_UNAVAILABLE),
    NOT_READ(LogReason.NOT_READ),
}

/**
 * Restaura una copia de seguridad (RF-BCK-008, docs/12): la combina con lo que hay, sin reemplazarlo. Antes guarda una
 * copia protectora, que sirve para deshacerla.
 */
@Singleton
class BackupRestore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val archive: BackupArchive,
    private val database: AtrilDatabase,
    private val dataStore: DataStore<Preferences>,
    private val readerSettings: ReaderSettingsRepository,
    private val files: BookFiles,
    private val fonts: FontStore,
    private val backups: BackupStore,
    private val storage: StorageSettings,
    private val folder: BookFolder,
    private val mover: BookMover,
    private val importer: BookImporter,
    private val log: BackupLog,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val work = File(context.cacheDir, "restore")
    private val protective = File(context.filesDir, "before-restore.zip")

    private val _working = MutableStateFlow(false)

    /** Se está restaurando o deshaciendo: solo se pueden cancelar los libros. */
    val working: StateFlow<Boolean> = _working.asStateFlow()

    private val _progress = MutableStateFlow<BookProgress?>(null)

    /** Los datos ya están y se guardan los libros. */
    val progress: StateFlow<BookProgress?> = _progress.asStateFlow()

    @Volatile
    private var booksCancelled = false

    fun cancelBooks() {
        booksCancelled = true
    }

    private val _notice = MutableStateFlow<RestoreNotice?>(null)
    val notice: StateFlow<RestoreNotice?> = _notice.asStateFlow()

    /** Cuándo fue la última restauración, si todavía se puede deshacer. */
    val undoable: Flow<LocalDateTime?> = _working.map { if (protective.exists()) localTime(protective.lastModified()) else null }
        .flowOn(Dispatchers.IO)

    fun dismissNotice() {
        _notice.value = null
    }

    /**
     * Comprueba y lee una copia, sin cambiar nada. Null si no se puede usar: [notice] dice por qué. [password]: solo hace falta
     * si la copia tiene una distinta de la que recuerda Atril.
     */
    suspend fun open(uri: Uri, password: String? = null): OpenedBackup? = withContext(Dispatchers.IO) {
        suspend fun fail(notice: RestoreNotice): OpenedBackup? {
            _notice.value = notice
            if (notice is RestoreNotice.Failure) log.add(LogEntry(LogEvent.OPENED, failed = true, notice.reason))
            return null
        }
        if (_working.value) return@withContext null
        try {
            if (!files.isReadable(uri)) return@withContext fail(RestoreNotice.Failure.NOT_READ)
            // Antes de traerla entera: se puede elegir cualquier archivo, también un vídeo enorme.
            val outer = files.open(uri)?.use(BackupArchive::manifest) ?: return@withContext fail(RestoreNotice.Failure.NOT_VALID)
            if (outer.getInt("format") > BackupArchive.NEWEST_FORMAT) return@withContext fail(RestoreNotice.Failure.NEWER)
            val key = BackupArchive.lock(outer)?.let { lock ->
                storage.backupKey.first()?.takeIf(lock::opens)
                    ?: password?.let { BackupKey.from(it, lock.salt, lock.iterations) }?.takeIf(lock::opens)
                    ?: return@withContext fail(RestoreNotice.Locked(uri, wrong = password != null))
            }
            val manifest = if (key == null) outer else files.open(uri)?.use { BackupArchive.manifest(BackupArchive.content(it, key)) }
            manifest ?: return@withContext fail(RestoreNotice.Failure.NOT_VALID)
            if (manifest.getInt("schema") > database.openHelper.readableDatabase.version) return@withContext fail(RestoreNotice.Failure.NEWER)
            val books = BackupArchive.books(manifest)
            val content = emptyWork()
            // Con libros puede ocupar cientos de megas: se lee donde está, y solo hasta el primero.
            val source = if (books.isEmpty()) opened().also { files.copyAndHash(uri, it) ?: return@withContext fail(RestoreNotice.Failure.NOT_READ) }.inputStream() else files.open(uri)
            source ?: return@withContext fail(RestoreNotice.Failure.NOT_READ)
            if (!source.use { BackupArchive.isIntact(BackupArchive.content(it, key), content) }) return@withContext fail(RestoreNotice.Failure.NOT_VALID)
            read(content, uri, key, books, localTime(Instant.parse(manifest.getString("createdAt")).toEpochMilli()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // La copia no es de fiar: una base de datos o unos ajustes mal formados fallan de cualquier manera.
            Log.w(TAG, "La copia no se puede usar", e)
            fail(if (e.isOutOfSpace()) RestoreNotice.Failure.NO_SPACE else RestoreNotice.Failure.NOT_VALID)
        }
    }

    /**
     * Combina [backup] con lo que hay: o entera, o no cambia nada. [recover]: también lo que se borró aquí hace menos de
     * 30 días. [fromCopy]: conflictos en los que gana la copia. Sigue aunque se salga de la pantalla. Después guarda los
     * libros que falten, uno a uno: si no se puede con todos, los datos y los ya guardados se quedan (L-5).
     */
    fun restore(backup: OpenedBackup, recover: Boolean, withSettings: Boolean, fromCopy: Set<String>) = start(LogEvent.RESTORED, backup.createdAt) {
        val before = File(work, "before.zip")
        archive.write(before)
        check(BackupArchive.isIntact(before)) { "La copia protectora no está completa" }

        val added = mutableListOf<File>()
        orUndoSettings(onFailure = { added.forEach(File::delete) }) {
            val fontIds = addFonts(backup.fonts, added)
            val here = readerSettings.settings.first()
            database.withTransaction {
                val dao = database.backupDao()
                val merged = BackupMerge(dao.read(), backup.data, recover, System.currentTimeMillis()).merged(fromCopy)
                // De 500 en 500: SQLite limita los valores de una consulta.
                merged.retagged.chunked(500).forEach { database.tagDao().clearNotes(it) }
                val collections = merged.rows.collections.map { it.copy(coverPath = it.coverPath?.let { path -> addCover(File(path), added) }) }
                dao.write(merged.rows.copy(collections = collections))
                dataStore.edit { now ->
                    // Se combinan siempre, como los resaltados.
                    val ownColors = mergedOwnColors(now[OWN_COLORS], backup.settings[OWN_COLORS])
                    if (withSettings) {
                        val installed = dictionariesOf(now[DICTIONARIES])
                        now += backup.settings
                        // Los de traducción llegarían sin archivo, y ya no se usan (docs/13, D-15).
                        now[DICTIONARIES] = installed.union(dictionariesOf(backup.settings[DICTIONARIES]).filter { it.givesDefinitions }).toJson()
                    }
                    now[OWN_COLORS] = ownColors
                }
                readerSettings.update { restoredReaderSettings(here, backup.readerSettings, fontIds, withSettings) }
            }
        }
        // Solo ahora sustituye a la anterior: si algo hubiera fallado, aquella seguiría sirviendo.
        if (!before.renameTo(protective)) Log.e(TAG, "La restauración no se podrá deshacer")
        val (returned, stopped) = if (backup.books.isEmpty()) 0 to null else addBooks(backup)
        RestoreNotice.Restored(
            unavailable = database.backupDao().books().count { it.deletedAt == null && !it.hasFile },
            // Con libros no se guarda otra vez: ocuparía lo mismo que los que acaba de traer (L-7).
            // Y una automática de dentro ya está guardada.
            kept = backup.books.isNotEmpty() || backups.isInside(backup.uri) || backups.keep(opened(), backup.createdAt),
            books = returned,
            stopped = stopped,
        )
    }

    /** Guarda en `libros` los EPUB de [backup] que faltan aquí. Devuelve cuántos libros lo recuperaron y, si no siguió, por qué. */
    private suspend fun addBooks(backup: OpenedBackup): Pair<Int, BooksStopped?> {
        suspend fun lost() = database.backupDao().books().filter { it.deletedAt == null && !files.isReadable(it.fileUri.toUri()) }.associateBy { it.contentHash }
        val inCopy = backup.books.associateBy { it.hash }
        val before = lost().keys intersect inCopy.keys
        var saved = 0
        var linked = 0
        val temp = files.tempFile()
        val stopped = try {
            val books = storage.folders.first()?.books ?: throw FolderUnavailable()
            // Los que ya estén en la carpeta se vinculan: guardarlos otra vez los duplicaría.
            folder.refresh { _, _ -> } ?: throw FolderUnavailable()
            val missing = lost()
            val wanted = inCopy.filterKeys { it in missing }
            linked = before.size - wanted.size
            val input = files.open(backup.uri) ?: throw IOException("La copia ya no se puede leer")
            var current = 0
            val complete = UntilCancelled(input).use { source ->
                BackupArchive.readBooks(BackupArchive.content(source, backup.key), wanted) { epub, content ->
                    // Los pequeños pueden estar ya leídos.
                    if (booksCancelled) throw BooksCancelled()
                    _progress.value = BookProgress(++current, wanted.size)
                    val hash = temp.outputStream().use { ContentHasher.copyAndHash(content, it) }
                    val book = missing.getValue(epub.hash)
                    if (hash != epub.hash) {
                        Log.w(TAG, "Un libro de la copia está dañado")
                    } else {
                        // El nombre viene de la copia, que no es de fiar.
                        if (!mover.place(book, temp, epubFileName(epub.name.removeSuffix(".epub")), books)) throw FolderUnavailable()
                        importer.restoreCover(book, temp)
                        saved++
                    }
                }
            }
            if (complete) null else BooksStopped.NOT_READ
        } catch (e: CancellationException) {
            throw e
        } catch (e: BooksCancelled) {
            BooksStopped.CANCELLED
        } catch (e: FolderUnavailable) {
            BooksStopped.FOLDER_UNAVAILABLE
        } catch (e: Exception) {
            // Los datos ya están restaurados: que falle un libro no puede decir lo contrario.
            Log.w(TAG, "No se pudieron guardar todos los libros", e)
            if (e.isOutOfSpace()) BooksStopped.NO_SPACE else BooksStopped.NOT_READ
        } finally {
            temp.delete()
            _progress.value = null
        }
        return linked + saved to stopped
    }

    private class BooksCancelled : IOException()

    private class FolderUnavailable : IOException()

    /** Deja de leer en cuanto se cancela, también a la mitad de un libro grande. */
    private inner class UntilCancelled(input: InputStream) : FilterInputStream(input) {
        override fun read(b: ByteArray, off: Int, len: Int): Int = if (booksCancelled) throw BooksCancelled() else super.read(b, off, len)
    }

    /** Deja todo como estaba antes de la última restauración (C-2); los libros importados después se quedan. */
    fun undo() = start(LogEvent.UNDONE) {
        val content = emptyWork()
        check(BackupArchive.isIntact(protective, content)) { "La copia protectora está dañada" }
        val before = readDatabase(content)
        val settings = readSettings(content)
        val folders = listOf(BackupArchive.COVERS, BackupArchive.FONTS)
        val names = folders.associateWith { File(content, it).list().orEmpty().toSet() }
        folders.forEach { putBack(File(content, it), File(context.filesDir, it)) }
        orUndoSettings {
            database.withTransaction {
                val dao = database.backupDao()
                dao.replaceWith(before.copy(books = booksAfterUndo(before.books, dao.books())))
                dataStore.edit { now ->
                    // Los diccionarios instalados después se quedan, como los libros.
                    val installed = dictionariesOf(now[DICTIONARIES]).withFiles(context).filter { !it.missing }
                    now.asMap().keys.filter { it !in BackupArchive.DEVICE_ONLY }.forEach { now.remove(it) }
                    now += settings
                    if (installed.isNotEmpty()) now[DICTIONARIES] = dictionariesOf(settings[DICTIONARIES]).union(installed).toJson()
                }
            }
        }
        // Lo que trajo la restauración, cuando ya nada lo usa.
        folders.forEach { folder -> File(context.filesDir, folder).listFiles()?.filter { it.name !in names.getValue(folder) }?.forEach(File::delete) }
        protective.delete()
        RestoreNotice.Undone
    }

    /** La copia que se está restaurando, tal como se eligió. */
    private fun opened() = File(work, "copia.zip")

    private fun start(event: LogEvent, copy: LocalDateTime? = null, action: suspend () -> RestoreNotice) {
        if (!_working.compareAndSet(expect = false, update = true)) return
        booksCancelled = false
        scope.launch(Dispatchers.IO) {
            val result = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo restaurar", e)
                if (e.isOutOfSpace()) RestoreNotice.Failure.NO_SPACE else RestoreNotice.Failure.NOT_RESTORED
            } finally {
                work.deleteRecursively()
            }
            _notice.value = result
            val restored = result as? RestoreNotice.Restored
            val failure = result as? RestoreNotice.Failure
            log.add(LogEntry(event, failure != null, failure?.reason ?: restored?.stopped?.reason, copy, restored?.books ?: 0))
        }.invokeOnCompletion { _working.value = false }
    }

    /** La base de datos se deshace sola si algo falla; los ajustes, que van aparte, los repone esto. */
    private suspend fun <T> orUndoSettings(onFailure: () -> Unit = {}, action: suspend () -> T): T {
        val before = dataStore.data.first()
        try {
            return action()
        } catch (e: Exception) {
            // Primero los archivos: sin espacio, los ajustes tampoco se podrían guardar.
            onFailure()
            dataStore.updateData { before }
            throw e
        }
    }

    /** La carpeta donde se extrae una copia, vacía. */
    private fun emptyWork(): File {
        work.deleteRecursively()
        return File(work, "content").apply { mkdirs() }
    }

    private suspend fun read(content: File, uri: Uri, key: BackupKey?, books: List<BookEpub>, createdAt: LocalDateTime): OpenedBackup {
        val covers = File(content, BackupArchive.COVERS)
        val data = readDatabase(content)
        val settings = readSettings(content)
        // Un ajuste de otro tipo haría fallar a Atril cada vez que se abriera: se leen aquí como los lee cada pantalla.
        val store = Fixed(settings)
        LibrarySettings(store).run { grid.first(); sort.first() }
        HighlightRepository(database.highlightDao(), store).run { lastColor.first(); ownColors.first() }
        dictionariesOf(settings[DICTIONARIES])
        bookLanguagesOf(settings)
        val here = database.backupDao().read()
        return OpenedBackup(
            createdAt = createdAt,
            // La ruta guardada es la del otro teléfono: solo vale el nombre.
            data = data.copy(collections = data.collections.map { it.copy(coverPath = it.coverPath?.let { path -> File(covers, File(path).name) }?.takeIf(::isCover)?.path) }),
            here = here,
            books = books,
            present = if (books.isEmpty()) emptySet() else here.books.filter { it.deletedAt == null && files.isReadable(it.fileUri.toUri()) }.map { it.contentHash }.toSet(),
            uri = uri,
            key = key,
            fonts = File(content, BackupArchive.FONTS).listFiles().orEmpty().filter { fontExtension(it.head()) != null && isFont(it) }.sortedBy { it.name },
            settings = settings,
            readerSettings = ReaderSettingsRepository(store).settings.first(),
        )
    }

    /** La abre con Room, que la pone al día si es de una versión anterior. */
    private suspend fun readDatabase(content: File): Snapshot {
        val file = File(content, BackupArchive.DATABASE)
        // Antes de dársela a Room: ante una base ilegible, la borraría y empezaría otra vacía.
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE) {}.use {
            check(it.isDatabaseIntegrityOk && it.version > 0) { "La base de datos de la copia está dañada" }
        }
        val copy = AtrilDatabase.build(context, file.path)
        try {
            return copy.backupDao().read()
        } finally {
            copy.close()
        }
    }

    private fun readSettings(content: File) = BackupArchive.settings(JSONObject(File(content, BackupArchive.SETTINGS).readText()))

    /** Añade las que no estén ya. Devuelve el identificador de cada una en la copia y el que tiene aquí. */
    private fun addFonts(copied: List<File>, added: MutableList<File>): Map<String, String> {
        val dir = fontsDir(context)
        val own = dir.listFiles().orEmpty().associate { it.inputStream().use(ContentHasher::hash) to it.name }
        return copied.associate { font ->
            val name = font.name
            name to (own[font.inputStream().use(ContentHasher::hash)] ?: fonts.keep(font).also { added += File(dir, it) })
        }
    }

    /** Con un nombre nuevo, para no pisar ninguna. */
    private fun addCover(cover: File, added: MutableList<File>): String {
        val target = File(File(context.filesDir, BackupArchive.COVERS), "${UUID.randomUUID()}.jpg")
        added += target
        cover.copyTo(target)
        return target.path
    }

    /** Renombrar sustituye cada archivo de una vez y no necesita más espacio. */
    private fun putBack(extracted: File, folder: File) {
        folder.mkdirs()
        extracted.listFiles().orEmpty().forEach { file ->
            if (!file.renameTo(File(folder, file.name))) throw IOException("No se pudo reponer ${file.name}")
        }
    }

    private fun localTime(millis: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

    private fun File.head() = inputStream().use { input -> ByteArray(4).also { input.read(it) } }

    /** Ajustes que solo se leen. */
    private class Fixed(preferences: Preferences) : DataStore<Preferences> {
        override val data = flowOf(preferences)

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = throw UnsupportedOperationException()
    }

    private companion object {
        const val TAG = "BackupRestore"

        /** Las que guarda Atril miden 400 × 600 (CollectionCovers); una enorme agotaría la memoria al enseñarla. */
        const val MAX_COVER_SIDE = 1000

        fun isCover(file: File): Boolean {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, size)
            return size.outWidth in 1..MAX_COVER_SIDE && size.outHeight in 1..MAX_COVER_SIDE
        }
    }
}
