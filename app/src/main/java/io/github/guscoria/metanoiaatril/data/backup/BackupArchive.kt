package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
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
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.copyDatabase
import io.github.guscoria.metanoiaatril.data.font.fontsDir
import io.github.guscoria.metanoiaatril.data.note.ExportedNote
import io.github.guscoria.metanoiaatril.data.note.NoteExport
import io.github.guscoria.metanoiaatril.data.settings.HandledIntents
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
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

/**
 * El archivo de una copia de seguridad (docs/12): un ZIP con la base de datos, las portadas de las colecciones, las letras
 * importadas, los ajustes y las notas en Markdown. El manifiesto lleva la huella de cada archivo, para comprobarla.
 */
class BackupArchive @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: AtrilDatabase,
    private val dataStore: DataStore<Preferences>,
) {
    /** Escribe la copia en [target]. Se puede cancelar en cualquier momento; quien llama borra [target]. */
    suspend fun write(target: File) = writing.withLock {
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
            val manifest = JSONObject()
                .put("format", FORMAT)
                .put("app", context.packageManager.getPackageInfo(context.packageName, 0).versionName)
                .put("schema", content.schema)
                .put("createdAt", Instant.now().toString())
                .put("counts", JSONObject(content.counts + ("fonts" to fonts.size)))
                .put("files", JSONObject(entries.mapValues { (_, file) -> file.inputStream().use(ContentHasher::hash) }))

            ZipOutputStream(target.outputStream().buffered()).use { zip ->
                // El primero, para poder leerlo sin recorrer el resto.
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(manifest.toString(2).toByteArray())
                entries.forEach { (name, file) ->
                    currentCoroutineContext().ensureActive()
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                }
            }
        } finally {
            work.deleteRecursively()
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
        const val FORMAT = 1
        private const val MANIFEST = "manifest.json"
        const val DATABASE = "atril.db"
        const val SETTINGS = "settings.json"
        private const val NOTES = "notas.md"
        const val COVERS = "collection-covers"
        const val FONTS = "fonts"

        /** Los únicos nombres que puede llevar una copia: ninguno sale de su carpeta al extraerlo. */
        private val NAMES = Regex("atril\\.db|settings\\.json|notas\\.md|(collection-covers|fonts)/[A-Za-z0-9_-]+\\.[a-z]+")

        // shortcut: los datos se leen enteros en memoria; la mayor medida ocupa 4 MB comprimida (docs/12); una falsa podría ser enorme.
        private const val MAX_BYTES = 512L * 1024 * 1024
        private const val MAX_TEXT_BYTES = 4L * 1024 * 1024

        /** Dos a la vez usarían la misma carpeta de trabajo. */
        private val writing = Mutex()

        /** El manifiesto de una copia, sin leer el resto; null si [input] no es una copia de Atril. */
        fun manifest(input: InputStream): JSONObject? = try {
            val zip = ZipInputStream(input)
            if (zip.nextEntry?.name == MANIFEST) JSONObject(Limited(zip, MAX_TEXT_BYTES).readBytes().decodeToString()) else null
        } catch (e: IOException) {
            Log.w(TAG, "No se puede leer el manifiesto", e)
            null
        } catch (e: JSONException) {
            Log.w(TAG, "El manifiesto de la copia no es válido", e)
            null
        }

        /**
         * Están todos los archivos del manifiesto, ninguno más, y ninguno ha cambiado. Con [into], los extrae ahí. El archivo
         * no es de fiar: pudo hacerlo cualquiera. Sin espacio para extraerlo, lanza la IOException.
         */
        fun isIntact(file: File, into: File? = null): Boolean = try {
            val hashes = file.inputStream().use(::manifest)?.getJSONObject("files") ?: return false
            ZipFile(file).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toSet() - MANIFEST
                var left = MAX_BYTES
                names == hashes.keys().asSequence().toSet() && names.all(NAMES::matches) && names.all { name ->
                    val input = Limited(zip.getInputStream(zip.getEntry(name)), if (name == SETTINGS) MAX_TEXT_BYTES else left)
                    val target = into?.let { File(it, name).apply { parentFile?.mkdirs() } }
                    val hash = input.use { if (target == null) ContentHasher.hash(it) else target.outputStream().use { out -> ContentHasher.copyAndHash(it, out) } }
                    left -= input.count
                    hash == hashes.getString(name)
                }
            }
        } catch (e: IOException) {
            if (e.isOutOfSpace()) throw e
            Log.w(TAG, "La copia no se puede leer", e)
            false
        } catch (e: JSONException) {
            Log.w(TAG, "El manifiesto de la copia no es válido", e)
            false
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
        internal val DEVICE_ONLY =
            setOf<Preferences.Key<*>>(StorageSettings.EXTERNAL_TREE_URI, StorageSettings.BACKUP_TREE_URI, HandledIntents.LAST_SIGNATURE)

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
            return preferences
        }
    }
}
