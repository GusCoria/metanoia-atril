package io.github.guscoria.metanoiaatril.data.db

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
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
            // Lo que se añadió después ya se puede usar.
            database.bookmarkDao().insert(listOf(BookmarkEntity("m1", "aaa", "{}", "En esto", null, null, 1, 1)))
        }

        assertEquals(22, version(file))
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

    @Test
    fun lasNotasDeUnLibroVuelvenAElYLasDeMisNotasNoCambian() = runBlocking {
        fun book(hash: String, deletedAt: Long? = null) =
            BookEntity(0, hash, "Libro $hash", null, null, null, null, StorageLocation.PRIVATE, "file:///$hash", 1, deletedAt = deletedAt)
        // Como nace una nota creada en el capítulo I de un libro.
        fun from(hash: String, id: String) = NoteEntity(
            id, hash, "Libro $hash", "Autora", "I", "Cita", "{}", 3, title = id, createdAt = 1, modifiedAt = 2,
            linkedBookHash = hash, linkedBookTitle = "Libro $hash", linkedBookAuthors = "Autora", linkedChapter = "I",
        )
        fun NoteEntity.movedTo(hash: String) = copy(linkedBookHash = hash, linkedBookTitle = "Libro $hash", linkedBookAuthors = null, linkedChapter = "II", linkedChapterHref = "2.xhtml")
        fun NoteEntity.withoutBook() = copy(linkedBookHash = null, linkedBookTitle = null, linkedBookAuthors = null, linkedChapter = null)
        val free = note("libre", "Libre")
        // Antes y después de migrar.
        val notes = listOf(
            from("a", "igual").let { it to it },
            from("a", "a otro libro").let { it.movedTo("b") to it },
            from("a", "a otro capítulo").let { it.movedTo("a") to it },
            from("a", "sin libro").let { it.withoutBook() to it },
            from("a", "en la papelera").copy(deletedAt = 9).let { it.withoutBook() to it },
            from("a", "a un libro eliminado").let { it.movedTo("eliminado").copy(linkSuspended = true) to it },
            // Su libro volvió, pero el usuario aún no ha dicho si la recupera (RF-NOT-018).
            from("a", "pendiente").copy(linkSuspended = true).let { it to it },
            from("eliminado", "eliminado, a otro").let { it.movedTo("b") to it.copy(linkSuspended = true) },
            from("eliminado", "eliminado, sin libro").let { it.withoutBook() to it.copy(linkSuspended = true) },
            from("desconocido", "sin ficha").let { it.withoutBook() to it.copy(linkSuspended = true) },
            free to free,
            free.copy(id = "libre con libro").movedTo("b").let { it to it },
        )
        open { database ->
            listOf(book("a"), book("b"), book("eliminado", deletedAt = 5)).forEach { database.bookDao().insert(it) }
            notes.forEach { (before, _) -> database.noteDao().insert(before) }
        }
        raw(file) { it.toVersion(17) }

        open { database -> notes.forEach { (_, after) -> assertEquals(after, database.noteDao().get(after.id)) } }
        assertEquals(17 to notes.size, version(copy) to notes(copy))
    }

    @Test
    fun lasDesmarcadasEnLa0330SiguenPendientes() = runBlocking {
        val recovered = NoteEntity(
            "recuperada", "a", "Libro a", "Autora", "I", "Cita", "{}", 3, title = "Cita", createdAt = 1, modifiedAt = 2,
            linkedBookHash = "a", linkedBookTitle = "Libro a", linkedBookAuthors = "Autora", linkedChapter = "I",
        )
        val free = note("libre", "Libre")
        val unchecked = recovered.copy(id = "desmarcada", linkedBookHash = null, linkedBookTitle = null, linkedBookAuthors = null, linkedChapter = null)
        open { database -> listOf(recovered, unchecked, free).forEach { database.noteDao().insert(it) } }
        raw(file) { it.toVersion(18) }

        open { database ->
            assertEquals(recovered.copy(id = "desmarcada", linkSuspended = true), database.noteDao().get("desmarcada"))
            assertEquals(recovered to free, database.noteDao().run { get("recuperada") to get("libre") })
        }
    }

    /** La 17 sin lo que añade, y con la nota n2 solo en el diario (-wal), como queda si Android cierra la app. */
    private suspend fun createVersion16() {
        val origin = File(dir, "origen.db")
        val database = AtrilDatabase.build(context, origin.path)
        database.noteDao().insert(note("n1", "Sobre Niebla"))
        database.close()
        raw(origin) { db ->
            val triggers = DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger'", null)
            assertEquals(7L, triggers)
            listOf("notes", "highlights", "tags", "collections", "collection_books", "finished_readings").forEach { db.execSQL("DROP TRIGGER mark_deleted_$it") }
            db.execSQL("DROP TABLE deletions")
            db.toVersion(16)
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

/**
 * La deja como una anterior a la 20, sin las columnas que se añadieron a las notas. Rehace la tabla, porque el SQLite
 * anterior a Android 14 no sabe quitar columnas; los índices se van con ella y se vuelven a crear.
 */
internal fun SQLiteDatabase.toVersion(version: Int) {
    // Lo que añade la 21.
    execSQL("DROP TABLE bookmarks")
    fun strings(sql: String) = rawQuery(sql, null).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
    val table = strings("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'notes'").single()
    val indexes = strings("SELECT sql FROM sqlite_master WHERE type IN ('index', 'trigger') AND tbl_name = 'notes' AND sql IS NOT NULL")
    val columns = strings("SELECT name FROM pragma_table_info('notes')").filterNot { it.startsWith("saved_") }.joinToString { "`$it`" }
    execSQL(table.replaceFirst("`notes`", "`notes_19`").replace(Regex(", `saved_\\w+` (TEXT|INTEGER)( DEFAULT NULL)?"), ""))
    execSQL("INSERT INTO notes_19 ($columns) SELECT $columns FROM notes")
    execSQL("DROP TABLE notes")
    execSQL("ALTER TABLE notes_19 RENAME TO notes")
    indexes.forEach(::execSQL)
    this.version = version
}
