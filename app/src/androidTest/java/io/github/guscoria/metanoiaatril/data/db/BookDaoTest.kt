package io.github.guscoria.metanoiaatril.data.db

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BookDaoTest {
    private lateinit var database: AtrilDatabase
    private lateinit var dao: BookDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        dao = database.bookDao()
    }

    @After
    fun tearDown() = database.close()

    private fun book(hash: String, title: String, addedAt: Long) = BookEntity(
        contentHash = hash, title = title, authors = null, language = "es", publisher = null, coverPath = null,
        storageLocation = StorageLocation.PRIVATE, fileUri = "file:///$hash.epub", addedAt = addedAt,
    )

    @Test
    fun buscaPorHuellaYOrdenaLosNoLeidosPorFechaDeIncorporacion() = runTest {
        dao.insert(book("aaa", "Primero", addedAt = 1))
        dao.insert(book("bbb", "Segundo", addedAt = 2))

        assertEquals("Primero", dao.findByHash("aaa")?.title)
        assertNull(dao.findByHash("zzz"))
        assertEquals(listOf("Segundo", "Primero"), dao.observeAll().first().map { it.title })
    }

    @Test
    fun loUltimoLeidoVaPrimero() = runTest {
        val old = dao.insert(book("aaa", "Leído antes", addedAt = 1))
        val recent = dao.insert(book("bbb", "Leído ahora", addedAt = 2))
        dao.insert(book("ccc", "Sin abrir", addedAt = 3))
        dao.updatePosition(old, "{}", progression = 0.1, readAt = 10)
        dao.updatePosition(recent, "{}", progression = 0.1, readAt = 20)

        assertEquals(listOf("Leído ahora", "Leído antes", "Sin abrir"), dao.observeAll().first().map { it.title })
    }

    @Test(expected = SQLiteConstraintException::class)
    fun rechazaDosLibrosConLaMismaHuella() = runTest {
        dao.insert(book("aaa", "Uno", addedAt = 1))
        dao.insert(book("aaa", "Copia", addedAt = 2))
    }

    @Test
    fun guardaLaPosicion() = runTest {
        val id = dao.insert(book("aaa", "Libro", addedAt = 1))
        dao.updatePosition(id, """{"href":"c1.xhtml"}""", progression = 0.42, readAt = 99)

        val saved = dao.get(id)!!
        assertEquals("""{"href":"c1.xhtml"}""", saved.locatorJson)
        assertEquals(0.42, saved.progression, 0.0)
        assertEquals(99L, saved.lastReadAt)
    }

    @Test
    fun laPosicionDeVozEsIndependienteDelProgreso() = runTest {
        val id = dao.insert(book("aaa", "Libro", addedAt = 1))
        dao.updatePosition(id, """{"href":"c1.xhtml"}""", progression = 0.42, readAt = 99)
        assertNull(dao.observeTtsPosition(id).first())

        dao.updateTtsPosition(id, """{"href":"c2.xhtml"}""")

        assertEquals("""{"href":"c2.xhtml"}""", dao.observeTtsPosition(id).first())
        val saved = dao.get(id)!!
        assertEquals("""{"href":"c1.xhtml"}""", saved.locatorJson)
        assertEquals(0.42, saved.progression, 0.0)
        assertEquals(99L, saved.lastReadAt)
    }
}
