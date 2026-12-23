package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.book.ContentHasher
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.font.fontsDir
import io.github.guscoria.metanoiaatril.data.note.ExportedNote
import io.github.guscoria.metanoiaatril.data.note.NoteExport
import io.github.guscoria.metanoiaatril.data.settings.HandledIntents
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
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
    suspend fun write(target: File) {
        val work = File(context.cacheDir, "backup-work").apply { deleteRecursively(); mkdirs() }
        try {
            val copy = File(work, DATABASE)
            copyDatabase(copy)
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

    /** Con la transacción abierta nadie más escribe: la base y su diario (-wal) se copian en el mismo estado. */
    private suspend fun copyDatabase(target: File) {
        val source = File(requireNotNull(database.openHelper.writableDatabase.path))
        database.withTransaction {
            source.copyTo(target)
            File("${source.path}-wal").takeIf(File::exists)?.copyTo(File("${target.path}-wal"))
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
        private const val FORMAT = 1
        private const val MANIFEST = "manifest.json"
        private const val DATABASE = "atril.db"
        private const val SETTINGS = "settings.json"
        private const val NOTES = "notas.md"
        private const val COVERS = "collection-covers"
        private const val FONTS = "fonts"

        /** Están todos los archivos del manifiesto, ninguno más, y ninguno ha cambiado. */
        fun isIntact(file: File): Boolean = try {
            ZipFile(file).use { zip ->
                val manifest = zip.getInputStream(zip.getEntry(MANIFEST) ?: return false).use { it.readBytes().decodeToString() }
                val hashes = JSONObject(manifest).getJSONObject("files")
                val names = zip.entries().asSequence().map { it.name }.toSet() - MANIFEST
                names == hashes.keys().asSequence().toSet() &&
                    names.all { name -> zip.getInputStream(zip.getEntry(name)).use(ContentHasher::hash) == hashes.getString(name) }
            }
        } catch (e: IOException) {
            Log.w(TAG, "La copia no se puede leer", e)
            false
        } catch (e: JSONException) {
            Log.w(TAG, "El manifiesto de la copia no es válido", e)
            false
        }

        /** Ajustes que solo valen en este teléfono: los permisos de carpetas no se pueden trasladar. */
        private val DEVICE_ONLY =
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
    }
}
