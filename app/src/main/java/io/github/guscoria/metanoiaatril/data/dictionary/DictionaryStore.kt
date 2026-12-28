package io.github.guscoria.metanoiaatril.data.dictionary

import android.content.Context
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.net.Uri
import android.os.StatFs
import android.text.Html
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.UUID
import java.util.zip.ZipException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Un diccionario ya extraído, a la espera de que el usuario lo instale. [languages]: null si su nombre no los dice (D-2). */
class DictionaryDraft internal constructor(internal val source: StarDict, val languages: Pair<String, String>?) {
    /** Sin el par de idiomas del final, que ya sale aparte. */
    val name = source.name.replace(Regex("\\s*\\([A-Za-z]{2,3}-[A-Za-z]{2,3}\\)$"), "").ifEmpty { source.name }.take(NAME_MAX_CHARS)
    val words = source.wordCount
    val date = source.date
    val size = source.installedSize

    private companion object {
        const val NAME_MAX_CHARS = 200
    }
}

/**
 * Los diccionarios instalados (docs/13). Cada uno es un archivo SQLite aparte de la base de datos de Atril: no hacen crecer
 * las copias de seguridad y eliminar uno es borrar su archivo. La lista va en los ajustes.
 */
@Singleton
class DictionaryStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>,
    private val files: BookFiles,
) {
    private val work = File(context.cacheDir, "dictionary")
    private val working = Mutex()

    val dictionaries: Flow<List<Dictionary>> = dataStore.data.map { it[DICTIONARIES] }.distinctUntilChanged().map(::read).flowOn(Dispatchers.IO)

    private fun read(json: String?) = dictionariesOf(json).withFiles(context).oneActivePerPair()

    private suspend fun update(transform: (List<Dictionary>) -> List<Dictionary>) {
        dataStore.edit { it[DICTIONARIES] = transform(read(it[DICTIONARIES])).toJson() }
    }

    /** Extrae [uri] y comprueba que sirva. Si no, lanza una [DictionaryException]. */
    suspend fun draft(uri: Uri): DictionaryDraft = working("leer") {
        clean()
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Sin contenido")
            val source = input.use { StarDict.unpack(it, work, checkpoint = { ensureActive(); checkSpace(0) }) }
            DictionaryDraft(source, languagePair(source.name, files.displayName(uri)))
        } catch (e: Throwable) {
            clean()
            throw e
        }
    }

    /** Instala [draft], o lo cambia por su versión anterior. [onWord] recibe cuántas palabras lleva. Al cancelar no deja nada. */
    suspend fun install(draft: DictionaryDraft, from: String, to: String, onWord: (Int) -> Unit = {}) = working("instalar") {
        try {
            checkSpace(draft.size)
            val built = File(work, "instalado")
            writeDictionary(draft.source, built) { ensureActive(); onWord(it) }
            val source = draft.source
            val new = Dictionary(
                id = UUID.randomUUID().toString(),
                name = draft.name,
                from = from,
                to = to,
                date = source.date,
                words = source.wordCount,
                size = built.length(),
                about = listOf(source.author, Html.fromHtml(source.description, Html.FROM_HTML_MODE_COMPACT).toString().trim())
                    .filter { it.isNotEmpty() }.joinToString("\n").take(ABOUT_MAX_CHARS),
            )
            withContext(NonCancellable) {
                val target = dictionaryFile(context, new.id).apply { parentFile?.mkdirs() }
                if (!built.renameTo(target)) throw IOException("No se pudo guardar el diccionario")
                try {
                    update { it.installing(new) }
                } catch (e: IOException) {
                    target.delete()
                    throw e
                }
                deleteUnlisted()
            }
        } finally {
            clean()
        }
    }

    suspend fun discard() = working("descartar") { clean() }

    /** El par que se eligió la última vez en el panel, por idioma de libro (docs/13, D-5): «fr» → «en-es». */
    val lastPairs: Flow<Map<String, String>> = dataStore.data.map(::lastPairsOf).distinctUntilChanged()

    suspend fun rememberPair(language: String, pair: String) {
        dataStore.edit { it[LAST_PAIRS] = (lastPairsOf(it) + (language to pair)).map { (book, chosen) -> "$book>$chosen" }.toSet() }
    }

    /** Las entradas de [text] en [dictionary]; null si su archivo no se puede leer. */
    suspend fun search(dictionary: Dictionary, text: String): List<DictionaryEntry>? = withContext(Dispatchers.IO) {
        val file = dictionaryFile(context, dictionary.id)
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY) {}.use { it.search(text) }
        } catch (e: SQLException) {
            Log.w(TAG, "No se pudo leer un diccionario", e)
            // Dañado ya no sirve: sin el archivo, en la lista sale «Falta el archivo» y se puede instalar otra vez (RF-DIC-005).
            if (e is SQLiteDatabaseCorruptException) file.delete()
            null
        }
    }

    suspend fun activate(id: String) = update { it.choosing(id) }

    suspend fun delete(id: String) = working("eliminar") {
        update { list -> list.filter { it.id != id }.oneActivePerPair() }
        deleteUnlisted()
    }

    /** Los archivos que ya no están en la lista: el eliminado o la versión anterior. */
    private suspend fun deleteUnlisted() {
        val listed = dictionariesOf(dataStore.data.first()[DICTIONARIES]).map { it.id }
        dictionariesDir(context).listFiles().orEmpty().filter { it.name !in listed }.forEach(File::delete)
    }

    private fun clean() {
        work.deleteRecursively()
        work.mkdirs()
    }

    /** RF-SYS-001: que quepa y quede sitio para lo demás. */
    private fun checkSpace(needed: Long) {
        if (StatFs(work.path).availableBytes < needed + FREE_MARGIN) throw DictionaryException(DictionaryProblem.NO_SPACE)
    }

    /** De uno en uno y fuera del hilo principal. Cualquier fallo sale como [DictionaryException], con su motivo. */
    private suspend fun <T> working(what: String, action: suspend CoroutineScope.() -> T): T = working.withLock {
        withContext(Dispatchers.IO) {
            try {
                action()
            } catch (e: DictionaryException) {
                throw e
            } catch (e: IOException) {
                Log.w(TAG, "No se pudo $what el diccionario", e)
                throw DictionaryException(
                    when {
                        e.isOutOfSpace() -> DictionaryProblem.NO_SPACE
                        e is EOFException || e is ZipException -> DictionaryProblem.DAMAGED
                        else -> DictionaryProblem.OTHER
                    },
                    e,
                )
            } catch (e: SQLException) {
                Log.w(TAG, "No se pudo $what el diccionario", e)
                throw DictionaryException(if (e.isOutOfSpace()) DictionaryProblem.NO_SPACE else DictionaryProblem.OTHER, e)
            } catch (e: SecurityException) {
                throw DictionaryException(DictionaryProblem.OTHER, e)
            } catch (e: IllegalArgumentException) {
                // Algunos proveedores responden así cuando el documento ya no existe.
                throw DictionaryException(DictionaryProblem.OTHER, e)
            }
        }
    }

    companion object {
        private const val TAG = "DictionaryStore"
        private const val FREE_MARGIN = 50L * 1024 * 1024
        private const val ABOUT_MAX_CHARS = 2000

        internal val DICTIONARIES = stringPreferencesKey("dictionaries")
        private val LAST_PAIRS = stringSetPreferencesKey("dictionary_last_pairs")

        internal fun lastPairsOf(settings: Preferences): Map<String, String> =
            settings[LAST_PAIRS].orEmpty().associate { it.substringBefore('>') to it.substringAfter('>') }
    }
}

private fun dictionariesDir(context: Context) = File(context.filesDir, "dictionaries")

internal fun dictionaryFile(context: Context, id: String) = File(dictionariesDir(context), id)

internal fun List<Dictionary>.withFiles(context: Context) = map { it.copy(missing = !dictionaryFile(context, it.id).exists()) }

/** Más que esto no se puede leer de una vez de SQLite en Android. Una entrada real ocupa unos kilobytes. */
private const val MAX_ENTRY_BYTES = 1024 * 1024

/**
 * Pasa [source] al archivo SQLite [target]: `entries`, cada entrada con su contenido tal como viene, y `words`, con lo que
 * se busca y a qué entrada lleva. Comprueba que estén todas las palabras y que sus entradas existan (RF-DIC-005).
 */
internal fun writeDictionary(source: StarDict, target: File, onWord: (Int) -> Unit) {
    SQLiteDatabase.openOrCreateDatabase(target, null).use { db ->
        // Se construye aparte y solo se usa si termina: sin diario tarda menos y no ocupa el doble.
        db.rawQuery("PRAGMA journal_mode = OFF", null).use { it.moveToFirst() }
        db.execSQL("PRAGMA synchronous = OFF")
        db.execSQL("CREATE TABLE format (types TEXT NOT NULL)")
        db.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY, word TEXT NOT NULL, body BLOB NOT NULL)")
        db.execSQL("CREATE TABLE words (key TEXT NOT NULL, entry INTEGER NOT NULL, PRIMARY KEY (key, entry)) WITHOUT ROWID")
        db.beginTransaction()
        try {
            db.execSQL("INSERT INTO format VALUES (?)", arrayOf(source.types))
            val addEntry = db.compileStatement("INSERT INTO entries VALUES (?, ?, ?)")
            val addWord = db.compileStatement("INSERT OR IGNORE INTO words VALUES (?, ?)")
            fun addWord(text: String, entry: Int) {
                addWord.bindString(1, dictionaryKey(text))
                addWord.bindLong(2, entry.toLong())
                addWord.executeInsert()
            }
            var count = 0
            RandomAccessFile(source.entries, "r").use { entries ->
                val length = entries.length()
                source.forEachWord { word, offset, size ->
                    if (offset < 0 || size !in 0..MAX_ENTRY_BYTES || offset + size > length) throw DictionaryException(DictionaryProblem.DAMAGED)
                    val body = ByteArray(size)
                    entries.seek(offset)
                    entries.readFully(body)
                    addEntry.bindLong(1, count.toLong())
                    addEntry.bindString(2, word)
                    addEntry.bindBlob(3, body)
                    addEntry.executeInsert()
                    addWord(word, count)
                    count++
                    if (count % PROGRESS_STEP == 0) onWord(count)
                }
            }
            if (count == 0 || count != source.wordCount) throw DictionaryException(DictionaryProblem.DAMAGED)
            source.forEachSynonym { form, word ->
                if (word !in 0 until count) throw DictionaryException(DictionaryProblem.DAMAGED)
                addWord(form, word)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

private const val PROGRESS_STEP = 500
