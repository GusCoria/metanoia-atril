package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.copyDatabase
import io.github.guscoria.metanoiaatril.data.font.fontsDir
import io.github.guscoria.metanoiaatril.data.note.ExportedNote
import io.github.guscoria.metanoiaatril.data.note.NoteExport
import io.github.guscoria.metanoiaatril.data.settings.HandledIntents
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.data.settings.moveOldGoals
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** El EPUB de un libro en una copia. [name]: el de su archivo. [uri]: dónde está en este teléfono, para guardarlo. */
data class BookEpub(val hash: String, val name: String, val size: Long, val uri: Uri? = null)

/** El archivo de [book] ya no se puede leer, o ya no es el que se importó. */
class BookUnreadable(val book: BookEpub, cause: Throwable? = null) : IOException("No se puede leer ${book.name}", cause)

/**
 * El archivo de una copia de seguridad (docs/12): un ZIP con la base de datos, las portadas de las colecciones, las letras
 * importadas, los ajustes y las notas en Markdown. El manifiesto lleva la huella de cada archivo, para comprobarla. Los
 * libros, si los lleva, van al final: lo demás se puede leer sin recorrerlos. Con contraseña, ese ZIP va cifrado dentro de
 * otro, que solo deja ver cuándo se hizo y cuántos libros lleva.
 */
class BackupArchive @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: AtrilDatabase,
    private val dataStore: DataStore<Preferences>,
    private val files: BookFiles,
) {
    suspend fun write(target: File) = target.outputStream().use { write(it) }

    /**
     * Escribe la copia en [output]. Se puede cancelar en cualquier momento; quien llama borra lo escrito. [onBook] recibe el
     * número de cada libro al empezarlo; si uno no se puede leer, lanza [BookUnreadable] y hay que empezar otra vez sin él.
     * [key]: para cifrarla; null si no lleva contraseña.
     */
    suspend fun write(output: OutputStream, books: List<BookEpub> = emptyList(), key: BackupKey? = null, onBook: (Int) -> Unit = {}) = writing.withLock {
        val work = File(context.cacheDir, "backup-work").apply { deleteRecursively(); mkdirs() }
        try {
            val copy = File(work, DATABASE)
            val source = File(requireNotNull(database.openHelper.writableDatabase.path))
            database.withTransaction { copyDatabase(source, copy) }
            val content = SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use(::prepare)

            val fonts = fontsDir(context).listFiles().orEmpty()
            val settings = File(work, SETTINGS).apply { writeText(settingsJson(dataStore.data.first()).toString()) }
            val entries = buildMap {
                put(DATABASE, copy)
                put(SETTINGS, settings)
                notes()?.let { put(NOTES, File(work, NOTES).apply { writeText(it) }) }
                content.covers.forEach { put("$COVERS/${it.name}", it) }
                fonts.forEach { put("$FONTS/${it.name}", it) }
            }
            val createdAt = Instant.now().toString()
            val manifest = JSONObject()
                .put("format", if (books.isEmpty()) FORMAT else FORMAT_WITH_BOOKS)
                .put("app", appVersion())
                .put("schema", content.schema)
                .put("createdAt", createdAt)
                .put("counts", JSONObject(content.counts + ("fonts" to fonts.size)))
                .put("files", JSONObject(entries.mapValues { (_, file) -> file.inputStream().use(ContentHasher::hash) }))
            if (books.isNotEmpty()) {
                manifest.put(BOOKS, JSONArray(books.map { JSONObject().put("hash", it.hash).put("name", it.name).put("size", it.size) }))
            }

            ZipOutputStream((if (key == null) output else sealed(output, key, books.size, createdAt)).buffered(BUFFER)).use { zip ->
                // El primero, para poder leerlo sin recorrer el resto.
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(manifest.toString(2).toByteArray())
                entries.forEach { (name, file) ->
                    currentCoroutineContext().ensureActive()
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                }
                zip.closeEntry()
                // Un EPUB ya está comprimido.
                zip.setLevel(Deflater.NO_COMPRESSION)
                books.forEachIndexed { i, book ->
                    currentCoroutineContext().ensureActive()
                    onBook(i + 1)
                    zip.putNextEntry(ZipEntry("$BOOKS/${book.hash}.epub"))
                    if (open(book).use { ContentHasher.copyAndHash(it, zip) } != book.hash) throw BookUnreadable(book)
                }
            }
        } finally {
            work.deleteRecursively()
        }
    }

    /** Pasa a [output] la copia de [input], sin sus libros. [key]: la suya, con la que se vuelve a cifrar; null si no tiene contraseña. */
    fun withoutBooks(input: InputStream, output: OutputStream, key: BackupKey?) {
        val source = ZipInputStream(content(input, key).buffered(BUFFER))
        val manifest = manifest(source) ?: throw IOException("La copia no tiene manifiesto")
        manifest.remove(BOOKS)
        manifest.put("format", FORMAT)
        ZipOutputStream((if (key == null) output else sealed(output, key, books = 0, manifest.getString("createdAt"))).buffered(BUFFER)).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest.toString(2).toByteArray())
            generateSequence { source.nextEntry?.name }.takeWhile { !it.startsWith("$BOOKS/") }.forEach {
                zip.putNextEntry(ZipEntry(it))
                source.copyTo(zip)
            }
        }
    }

    private fun appVersion() = context.packageManager.getPackageInfo(context.packageName, 0).versionName

    /** El ZIP de fuera de una copia con contraseña; lo que se escriba va cifrado dentro. */
    private fun sealed(output: OutputStream, key: BackupKey, books: Int, createdAt: String): OutputStream {
        val lock = BackupLock.of(key)
        val manifest = JSONObject()
            .put("format", FORMAT_ENCRYPTED)
            .put("app", appVersion())
            .put("createdAt", createdAt)
            .put(BOOK_COUNT, books)
            .put(LOCK, lock.json())
        val zip = ZipOutputStream(output.buffered(BUFFER))
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write(manifest.toString(2).toByteArray())
        zip.closeEntry()
        // Lo cifrado no se puede comprimir.
        zip.setLevel(Deflater.NO_COMPRESSION)
        zip.putNextEntry(ZipEntry(SEALED))
        return lock.seal(zip, key)
    }

    /** Distingue no poder leer el libro de no poder escribir la copia. */
    private fun open(book: BookEpub): InputStream {
        val input = book.uri?.let(files::open) ?: throw BookUnreadable(book)
        return object : FilterInputStream(input) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = try {
                super.read(b, off, len)
            } catch (e: IOException) {
                throw BookUnreadable(book, e)
            }
        }
    }

    private class Content(val schema: Int, val counts: Map<String, Int>, val covers: List<File>)

    /** Deja la copia en un solo archivo, sin lo que solo vale en este teléfono ni restos de lo que ya se borró. */
    private fun prepare(db: SQLiteDatabase): Content {
        db.delete("folder_files", null, null)
        val journal = DatabaseUtils.stringForQuery(db, "PRAGMA journal_mode=DELETE", null)
        check(journal.equals("delete", ignoreCase = true)) { "La copia sigue con el diario $journal" }
        // Es una copia temporal que después se comprueba: esperar al disco en cada paso solo la hace más lenta.
        db.execSQL("PRAGMA synchronous=OFF")
        db.execSQL("VACUUM")
        check(db.isDatabaseIntegrityOk) { "La copia de la base de datos está dañada" }
        return Content(
            schema = db.version,
            counts = mapOf(
                "books" to db.count("books", "deleted_at IS NULL"),
                "notes" to db.count("notes", "deleted_at IS NULL"),
                "highlights" to db.count("highlights"),
                "bookmarks" to db.count("bookmarks"),
                "collections" to db.count("collections"),
            ),
            covers = db.rawQuery("SELECT cover_path FROM collections WHERE cover_path IS NOT NULL", null).use { cursor ->
                buildList { while (cursor.moveToNext()) add(File(cursor.getString(0))) }.filter(File::exists)
            },
        )
    }

    private fun SQLiteDatabase.count(table: String, where: String? = null) = DatabaseUtils.queryNumEntries(this, table, where).toInt()

    /** Las de Mis notas, sin la papelera, para leerlas sin Atril; null si no hay ninguna. */
    private suspend fun notes(): String? {
        val notes = database.noteDao().observeActive().first().ifEmpty { return null }
        val tags = database.tagDao().observeNoteTags().first().groupBy({ it.noteId }, { it.name })
        return NoteExport.markdown(notes.map { ExportedNote(it, tags[it.id].orEmpty().sorted()) })
    }

    companion object {
        private const val TAG = "BackupArchive"

        /** Cambia si una versión nueva escribe algo que las anteriores no sabrían leer. */
        private const val FORMAT = 1

        /** Las que llevan libros: una versión que no los conoce pide actualizar, en vez de dejarlos fuera sin decirlo. */
        private const val FORMAT_WITH_BOOKS = 2
        private const val FORMAT_ENCRYPTED = 3
        const val NEWEST_FORMAT = FORMAT_ENCRYPTED
        private const val MANIFEST = "manifest.json"
        const val DATABASE = "atril.db"
        const val SETTINGS = "settings.json"
        private const val NOTES = "notas.md"
        const val COVERS = "collection-covers"
        const val FONTS = "fonts"
        private const val BOOKS = "books"
        private const val BOOK_COUNT = "bookCount"
        private const val LOCK = "encryption"
        private const val SEALED = "copia.cifrada"
        private const val BUFFER = 64 * 1024

        /** Los únicos nombres que puede llevar una copia: ninguno sale de su carpeta al extraerlo. */
        private val NAMES = Regex("atril\\.db|settings\\.json|notas\\.md|(collection-covers|fonts)/[A-Za-z0-9_-]+\\.[a-z]+")

        // shortcut: los datos se leen enteros en memoria; la mayor medida ocupa 4 MB comprimida (docs/12); una falsa podría ser enorme.
        private const val MAX_BYTES = 512L * 1024 * 1024
        private const val MAX_TEXT_BYTES = 4L * 1024 * 1024

        /** Dos a la vez usarían la misma carpeta de trabajo. */
        private val writing = Mutex()

        /** El manifiesto de una copia, sin leer el resto; null si [input] no es una copia de Atril. */
        fun manifest(input: InputStream): JSONObject? = manifest(ZipInputStream(input))

        private fun manifest(zip: ZipInputStream): JSONObject? = try {
            if (zip.nextEntry?.name == MANIFEST) JSONObject(Limited(zip, MAX_TEXT_BYTES).readBytes().decodeToString()) else null
        } catch (e: IOException) {
            Log.w(TAG, "No se puede leer el manifiesto", e)
            null
        } catch (e: JSONException) {
            Log.w(TAG, "El manifiesto de la copia no es válido", e)
            null
        }

        /** null si la copia no tiene contraseña. */
        internal fun lock(manifest: JSONObject): BackupLock? = manifest.optJSONObject(LOCK)?.let(BackupLock::from)

        /** La copia de [input] ya descifrada con [key], o tal cual si es null. Lo demás la lee como si no tuviera contraseña. */
        fun content(input: InputStream, key: BackupKey?): InputStream {
            if (key == null) return input
            val zip = ZipInputStream(input.buffered(BUFFER))
            val lock = manifest(zip)?.let(::lock)
            if (lock == null || zip.nextEntry?.name != SEALED) throw IOException("La copia cifrada no está completa")
            return lock.open(zip, key)
        }

        /** Cuántos libros lleva una copia, también si tiene contraseña. */
        fun bookCount(manifest: JSONObject): Int = manifest.optInt(BOOK_COUNT, books(manifest).size)

        /** Los libros que lleva una copia, según su manifiesto. */
        fun books(manifest: JSONObject): List<BookEpub> = manifest.optJSONArray(BOOKS)?.let { list ->
            List(list.length()) { i -> list.getJSONObject(i).run { BookEpub(getString("hash"), getString("name"), getLong("size")) } }
        }.orEmpty()

        fun isIntact(file: File, into: File? = null): Boolean = file.inputStream().use { isIntact(it, into) }

        /**
         * Están todos los archivos del manifiesto, ninguno más, y ninguno ha cambiado. Con [into], los extrae ahí. El archivo
         * no es de fiar: pudo hacerlo cualquiera. Sin espacio para extraerlo, lanza la IOException. No llega a los libros:
         * cada uno se comprueba al leerlo ([readBooks]).
         */
        fun isIntact(input: InputStream, into: File? = null): Boolean = try {
            val zip = ZipInputStream(input.buffered(BUFFER))
            val hashes = manifest(zip)?.getJSONObject("files") ?: return false
            val missing = hashes.keys().asSequence().toMutableSet()
            var left = MAX_BYTES
            for (name in generateSequence { zip.nextEntry?.name }.takeWhile { !it.startsWith("$BOOKS/") }) {
                if (!missing.remove(name) || !NAMES.matches(name)) return false
                val entry = Limited(zip, if (name == SETTINGS) MAX_TEXT_BYTES else left)
                val target = into?.let { File(it, name).apply { parentFile?.mkdirs() } }
                val hash = if (target == null) ContentHasher.hash(entry) else target.outputStream().use { ContentHasher.copyAndHash(entry, it) }
                left -= entry.count
                if (hash != hashes.getString(name)) return false
            }
            missing.isEmpty()
        } catch (e: IOException) {
            if (e.isOutOfSpace()) throw e
            Log.w(TAG, "La copia no se puede leer", e)
            false
        } catch (e: JSONException) {
            Log.w(TAG, "El manifiesto de la copia no es válido", e)
            false
        }

        /**
         * Recorre los libros de una copia y da a [onBook] los de [wanted], por su huella, sin comprobarlos. false si se acaba
         * sin haberlos encontrado todos.
         */
        // shortcut: lee la copia seguida; si está dañada a la mitad, los libros de después no se recuperan.
        suspend fun readBooks(input: InputStream, wanted: Map<String, BookEpub>, onBook: suspend (BookEpub, InputStream) -> Unit): Boolean {
            val zip = ZipInputStream(input.buffered(BUFFER))
            var left = wanted
            while (left.isNotEmpty()) {
                val name = zip.nextEntry?.name ?: return false
                val book = left[name.removePrefix("$BOOKS/").removeSuffix(".epub")] ?: continue
                left = left - book.hash
                onBook(book, Limited(zip, book.size))
            }
            return true
        }

        /** Lo comprimido puede ocupar mucho más de lo que aparenta: se corta al pasar de [max] bytes. */
        private class Limited(input: InputStream, private val max: Long) : FilterInputStream(input) {
            var count = 0L
                private set

            override fun read(): Int = super.read().also { if (it >= 0) add(1) }

            override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) add(it) }

            private fun add(bytes: Int) {
                count += bytes
                if (count > max) throw IOException("La copia ocupa más de $max bytes")
            }
        }

        /** Ajustes que solo valen en este teléfono: los permisos de carpetas no se pueden trasladar. */
        internal val DEVICE_ONLY: Set<Preferences.Key<*>> = StorageSettings.DEVICE_ONLY + HandledIntents.LAST_SIGNATURE

        /** Agrupados por tipo: DataStore lo exige al leerlos y JSON no distingue 1 de 1.0. Los ajustes nuevos entran solos. */
        internal fun settingsJson(preferences: Preferences): JSONObject {
            val json = JSONObject()
            preferences.asMap().filterKeys { it !in DEVICE_ONLY }.forEach { (key, value) ->
                val type = when (value) {
                    is Boolean -> "boolean"
                    is Int -> "int"
                    is Long -> "long"
                    is Float -> "float"
                    is Double -> "double"
                    is String -> "string"
                    is Set<*> -> "stringSet"
                    else -> error("Tipo de ajuste sin contemplar: ${key.name}")
                }
                val group = json.optJSONObject(type) ?: JSONObject().also { json.put(type, it) }
                group.put(key.name, if (value is Set<*>) JSONArray(value) else value)
            }
            return json
        }

        /** Lo contrario de [settingsJson]. */
        internal fun settings(json: JSONObject): Preferences {
            val preferences = mutablePreferencesOf()
            fun group(type: String, put: JSONObject.(String) -> Unit) {
                json.optJSONObject(type)?.run { keys().forEach { put(it) } }
            }
            group("boolean") { preferences[booleanPreferencesKey(it)] = getBoolean(it) }
            group("int") { preferences[intPreferencesKey(it)] = getInt(it) }
            group("long") { preferences[longPreferencesKey(it)] = getLong(it) }
            group("float") { preferences[floatPreferencesKey(it)] = getDouble(it).toFloat() }
            group("double") { preferences[doublePreferencesKey(it)] = getDouble(it) }
            group("string") { preferences[stringPreferencesKey(it)] = getString(it) }
            group("stringSet") { name -> preferences[stringSetPreferencesKey(name)] = getJSONArray(name).let { list -> List(list.length(), list::getString) }.toSet() }
            DEVICE_ONLY.forEach { preferences.remove(it) }
            preferences.moveOldGoals(LocalDate.now())
            return preferences
        }
    }
}
