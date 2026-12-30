package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Marcas de lo borrado (docs/12, C-1). */
@RunWith(AndroidJUnit4::class)
class DeletionMarksTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: AtrilDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).addCallback(DeletionMarks).build()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun cadaFormaDeBorrarUnaNotaDejaMarca() = runBlocking {
        val notes = database.noteDao()
        listOf("una", "varias", "caducada", "vaciada", "activa").forEach { notes.insert(note(it, "x")) }
        notes.insert(note("vacia", ""))

        notes.setDeletedAll(listOf("una", "varias", "caducada", "vaciada"), 5)
        assertEquals("En la papelera sigue existiendo", emptySet<String>(), marks())

        notes.deleteForever("una")
        notes.deleteForeverAll(listOf("varias"))
        notes.setDeleted("caducada", 1)
        notes.deleteTrashedBefore(3)
        notes.emptyTrash()
        notes.deleteIfEmpty("vacia")
        notes.deleteIfEmpty("activa")

        assertEquals(setOf("NOTE una", "NOTE varias", "NOTE caducada", "NOTE vaciada", "NOTE vacia"), marks())
    }

    @Test
    fun losMarcadoresQuitadosJuntosDejanUnaMarcaCadaUno() = runBlocking {
        val bookmarks = listOf("m1", "m2", "m3").map { BookmarkEntity(it, "aaa", "{}", "En esto", null, null, 1, 1) }
        database.bookmarkDao().insert(bookmarks)
        database.bookmarkDao().edit("m3", "Los molinos", "Para leer en voz alta", 2)
        database.bookmarkDao().delete(listOf("m1", "m2"))
        assertEquals(setOf("BOOKMARK m1", "BOOKMARK m2"), marks())

        val left = database.bookmarkDao().observeForBook("aaa").first()
        assertEquals(listOf(bookmarks[2].copy(title = "Los molinos", description = "Para leer en voz alta", modifiedAt = 2)), left)
    }

    @Test
    fun resaltadosYEtiquetas() = runBlocking {
        val highlight = HighlightEntity("r1", "aaa", "{}", "texto", 0, null, null, 1, 1)
        database.highlightDao().insert(highlight)
        database.noteDao().insert(note("n1", "x"))
        val tag = database.tagDao().obtain("Niebla", "niebla")
        database.tagDao().tagNotes(listOf("n1"), listOf(tag), replace = false)

        database.tagDao().removeFromNote("n1", tag)
        assertEquals("Quitarla de una nota cambia la nota, no borra nada", emptySet<String>(), marks())

        database.tagDao().delete(tag)
        database.highlightDao().delete("r1")
        assertEquals(setOf("TAG niebla", "HIGHLIGHT r1"), marks())

        // Deshacer y volver a borrar: sigue habiendo una sola marca.
        database.highlightDao().insert(highlight)
        database.highlightDao().delete("r1")
        assertEquals(setOf("TAG niebla", "HIGHLIGHT r1"), marks())
    }

    @Test
    fun unaLecturaQuitadaDeLaCuenta() = runBlocking {
        val reading = FinishedReadingEntity("aaa", 20)
        database.bookDao().saveFinishedReading(reading)
        database.bookDao().deleteFinishedReading(reading)
        assertEquals(setOf("FINISHED aaa 20"), marks())
    }

    @Test
    fun coleccionesYSusLibros() = runBlocking {
        val collections = database.collectionDao()
        listOf("c1", "c2").forEach { collections.insert(CollectionEntity(it, it, it, 1)) }
        collections.setBooks(listOf("aaa", "bbb", "ccc"), mapOf("c1" to true, "c2" to true), emptyList())

        collections.removeBook("c1", "aaa")
        collections.setBooks(listOf("bbb"), mapOf("c1" to false), emptyList())
        assertEquals(setOf("COLLECTION_BOOK c1 aaa", "COLLECTION_BOOK c1 bbb"), marks())

        // Con la colección entera basta su marca.
        collections.delete("c2")
        assertEquals(setOf("COLLECTION_BOOK c1 aaa", "COLLECTION_BOOK c1 bbb", "COLLECTION c2"), marks())
    }

    @Test
    fun lasMarcasCaducanALosTreintaDias() = runBlocking {
        val file = File(context.cacheDir, "marks-test/prueba.db").apply { parentFile!!.deleteRecursively(); parentFile!!.mkdirs() }
        try {
            database.close()
            database = AtrilDatabase.build(context, file.path)
            val before = System.currentTimeMillis()
            listOf("reciente", "antigua").forEach { database.noteDao().insert(note(it, "x").copy(deletedAt = 1)) }
            database.noteDao().emptyTrash()
            val sql = database.openHelper.writableDatabase
            sql.query("SELECT MIN(deleted_at), MAX(deleted_at) FROM deletions").use {
                it.moveToFirst()
                // El reloj de SQLite va en segundos.
                assertTrue(it.getLong(0) >= before - 1000 && it.getLong(1) <= System.currentTimeMillis())
            }
            sql.execSQL("UPDATE deletions SET deleted_at = deleted_at - $KEPT_MS - 60000 WHERE item = 'antigua'")
            database.close()

            database = AtrilDatabase.build(context, file.path)
            assertEquals(setOf("NOTE reciente"), marks())
        } finally {
            database.close()
            file.parentFile!!.deleteRecursively()
        }
    }

    private fun marks(): Set<String> = database.openHelper.readableDatabase.query("SELECT kind || ' ' || item FROM deletions").use {
        buildSet { while (it.moveToNext()) add(it.getString(0)) }
    }

    private fun note(id: String, title: String) =
        NoteEntity(id, null, null, null, null, null, null, null, title = title, createdAt = 1, modifiedAt = 1)
}
