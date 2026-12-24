package io.github.guscoria.metanoiaatril.data.db

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Copia previa a una migración (RF-UPD-002), con bases de datos propias en la caché: no toca la del usuario. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private lateinit var context: Context
    private lateinit var dir: File
    private val file get() = File(dir, "prueba.db")
    private val copy get() = File(beforeMigration(file), "prueba.db")

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        dir = File(context.cacheDir, "migration-test").apply { deleteRecursively(); mkdirs() }
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun antesDeMigrarSeGuardaLaBaseComoEstaba() = runBlocking {
        createVersion16()

        open { database ->
            assertEquals("Sobre Niebla", database.noteDao().get("n1")?.title)
            // Escrita justo antes de que Android cerrara la app: solo estaba en el diario.
            assertEquals("Solo en el diario", database.noteDao().get("n2")?.title)
        }

        assertEquals(17, version(file))
        assertEquals(16, version(copy))
        assertEquals(2, notes(copy))
    }

    @Test
    fun sinMigracionNoHayCopiaYLaAnteriorCaduca() = runBlocking {
        open { it.noteDao().insert(note("n1", "Sobre Niebla")) }
        assertFalse(copy.exists())

        copy.parentFile!!.mkdirs()
        copy.writeText("de otra migración")
        open { it.noteDao().get("n1") }
        assertTrue(copy.exists())

        copy.parentFile!!.setLastModified(System.currentTimeMillis() - KEPT_MS - 60_000)
        open { it.noteDao().get("n1") }
        assertFalse(copy.parentFile!!.exists())
    }

    @Test
    fun siLaMigracionFallaLosDatosSiguenComoEstaban() = runBlocking {
        createVersion16()
        // Una tabla con ese nombre y otras columnas: Room la rechaza al terminar de migrar.
        raw(file) { it.execSQL("CREATE TABLE deletions (otra TEXT)") }

        try {
            open { it.noteDao().get("n1") }
            fail("La migración tenía que fallar")
        } catch (_: IllegalStateException) {
        }
        assertEquals(16, version(file))
        assertEquals(2, notes(file))
        assertEquals(2, notes(copy))

        // Una versión corregida la abre con todo.
        raw(file) { it.execSQL("DROP TABLE deletions") }
        open { assertEquals("Sobre Niebla", it.noteDao().get("n1")?.title) }
    }

    /** La 17 sin lo que añade, y con la nota n2 solo en el diario (-wal), como queda si Android cierra la app. */
    private suspend fun createVersion16() {
        val origin = File(dir, "origen.db")
        val database = AtrilDatabase.build(context, origin.path)
        database.noteDao().insert(note("n1", "Sobre Niebla"))
        database.close()
        raw(origin) { db ->
            val triggers = DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger'", null)
            assertEquals(5L, triggers)
            listOf("notes", "highlights", "tags", "collections", "collection_books").forEach { db.execSQL("DROP TRIGGER mark_deleted_$it") }
            db.execSQL("DROP TABLE deletions")
            db.version = 16
        }
        raw(origin) { db ->
            db.enableWriteAheadLogging()
            db.execSQL("INSERT INTO notes (id, title, content, created_at, modified_at) VALUES ('n2', 'Solo en el diario', '', 1, 1)")
            copyDatabase(origin, file)
        }
        assertTrue(File("${file.path}-wal").length() > 0)
    }

    private suspend fun open(block: suspend (AtrilDatabase) -> Unit) {
        val database = AtrilDatabase.build(context, file.path)
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private fun version(file: File) = raw(file) { it.version }

    private fun notes(file: File) = raw(file) { DatabaseUtils.queryNumEntries(it, "notes").toInt() }

    private fun <T> raw(file: File, block: (SQLiteDatabase) -> T): T =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use(block)

    private fun note(id: String, title: String) =
        NoteEntity(id, null, null, null, null, null, null, null, title = title, createdAt = 1, modifiedAt = 1)
}
