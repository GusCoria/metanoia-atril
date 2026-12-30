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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun losTerminadosVanAlFinalYSoloSeMarcanUnaVez() = runTest {
        val finished = dao.insert(book("aaa", "Terminado", addedAt = 1))
        dao.insert(book("bbb", "Sin abrir", addedAt = 2))
        dao.updatePosition(finished, "{}", progression = 1.0, readAt = 10)

        assertTrue(dao.markFinished(finished, finishedAt = 20))
        assertFalse(dao.markFinished(finished, finishedAt = 30))
        assertEquals(listOf("Sin abrir", "Terminado"), dao.observeAll().first().map { it.title })

        dao.unmarkFinished(finished)
        val saved = dao.get(finished)!!
        assertNull(saved.finishedAt)
        assertEquals("{}", saved.locatorJson)
    }

    @Test
    fun empezarDeNuevoReiniciaProgresoYPosiciones() = runTest {
        val id = dao.insert(book("aaa", "Libro", addedAt = 1))
        dao.updatePosition(id, "{}", progression = 1.0, readAt = 10)
        dao.updateTtsPosition(id, "{}")
        dao.markFinished(id, finishedAt = 20)

        dao.restart(id)

        val saved = dao.get(id)!!
        assertNull(saved.finishedAt)
        assertNull(saved.locatorJson)
        assertNull(saved.ttsLocatorJson)
        assertEquals(0.0, saved.progression, 0.0)
    }

    @Test
    fun elHistorialConservaLasRelecturasYDeshacerSoloQuitaLaUltima() = runTest {
        val id = dao.insert(book("aaa", "Libro", addedAt = 1))
        dao.markFinished(id, finishedAt = 20)
        dao.markFinished(id, finishedAt = 25) // Ya estaba terminado: no se anota.
        dao.restart(id)
        dao.markFinished(id, finishedAt = 30)
        assertEquals(listOf(20L, 30L), dao.getFinishedReadings().map { it.finishedAt })

        dao.unmarkFinished(id)
        assertEquals(listOf(FinishedReadingEntity("aaa", 20)), dao.getFinishedReadings())
    }

    @Test
    fun lasLecturasTerminadasDicenCualSonYSePuedenQuitarSinTocarElLibro() = runTest {
        val id = dao.insert(book("aaa", "Niebla", addedAt = 1))
        dao.markFinished(id, finishedAt = 20)
        dao.restart(id)
        dao.markFinished(id, finishedAt = 30)
        dao.markDeleted(id, deletedAt = 40)
        fun FinishedBook.told() = Triple(book.title, readAt, number)
        assertEquals(mapOf("aaa" to 2), dao.observeTimesFinished().first())
        assertEquals("Un libro eliminado sigue contando", listOf(Triple("Niebla", 30L, 2), Triple("Niebla", 20L, 1)), dao.observeFinishedBooks().first().map { it.told() })

        val first = FinishedReadingEntity("aaa", 20)
        dao.deleteFinishedReading(first)
        assertEquals(listOf(Triple("Niebla", 30L, 1)), dao.observeFinishedBooks().first().map { it.told() })
        assertEquals("Sigue terminado", 30L, dao.findByHash("aaa")?.finishedAt)

        dao.saveFinishedReading(first)
        assertEquals(listOf(2, 1), dao.observeFinishedBooks().first().map { it.number })
    }

    private fun note(id: String, hash: String?, trashedAt: Long? = null) = NoteEntity(
        id, hash, null, null, null, null, null, null, title = id, createdAt = 1, modifiedAt = 1, deletedAt = trashedAt, linkedBookHash = hash,
    )

    @Test
    fun eliminarYReimportarConservaElProgresoYNoAsociaNotasSinPermiso() = runTest {
        val notes = database.noteDao()
        val id = dao.insert(book("aaa", "Libro", addedAt = 1))
        dao.insert(book("bbb", "Otro", addedAt = 2))
        dao.updatePosition(id, "{}", progression = 0.5, readAt = 10)
        dao.setFavorite(id, true)
        listOf(note("uno", "aaa"), note("dos", "aaa"), note("papelera", "aaa", trashedAt = 5), note("otro", "bbb")).forEach { notes.insert(it) }

        dao.markDeleted(id, deletedAt = 20)
        assertNull(dao.get(id))
        assertEquals(listOf("Otro"), dao.observeAll().first().map { it.title })
        assertEquals(setOf("uno", "dos"), notes.observeSuspended().first().map { it.id }.toSet())
        assertFalse(notes.get("otro")!!.linkSuspended)

        // Reimportar: vuelve el progreso, pero las notas esperan permiso.
        dao.update(dao.findByHash("aaa")!!.copy(fileUri = "file:///nuevo.epub", deletedAt = null))
        val back = dao.get(id)!!
        assertEquals(0.5, back.progression, 0.0)
        assertTrue(back.favorite)
        assertEquals(2, notes.observeSuspended().first().size)

        // La que no se recupera sigue pendiente.
        notes.reactivateLinks(listOf("uno"))
        assertEquals("aaa" to false, notes.get("uno")!!.let { it.linkedBookHash to it.linkSuspended })
        assertEquals(listOf("dos"), notes.observeSuspended().first().map { it.id })

        // La que estaba en la papelera se ofrece al restaurarla.
        notes.setDeleted("papelera", null)
        assertEquals(setOf("dos", "papelera"), notes.observeSuspended().first().map { it.id }.toSet())
        notes.reactivateLinks(listOf("dos", "papelera"))
        assertEquals(emptyList<NoteEntity>(), notes.observeSuspended().first())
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
