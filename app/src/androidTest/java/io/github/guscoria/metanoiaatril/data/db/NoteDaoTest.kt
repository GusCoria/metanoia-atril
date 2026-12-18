package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteDaoTest {

    @Test
    fun lasEliminadasNoSeMuestranYSePuedenRecuperar() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val dao = database.noteDao()
            fun note(id: String, createdAt: Long) = NoteEntity(
                id = id, bookHash = "aaa", bookTitle = "Libro", bookAuthors = null, chapter = null, quote = "Cita",
                locatorJson = null, page = 3, title = "Cita", createdAt = createdAt, modifiedAt = createdAt,
            )
            dao.insert(note("antigua", 1))
            dao.insert(note("reciente", 2))
            assertEquals(listOf("reciente", "antigua"), dao.observeActive().first().map { it.id })

            dao.setDeleted("reciente", 10)
            assertEquals(listOf("antigua"), dao.observeActive().first().map { it.id })
            dao.setDeleted("reciente", null)
            assertEquals(2, dao.observeActive().first().size)

            // Papelera: solo se borra definitivamente lo que está en ella, y por antigüedad.
            dao.deleteForever("antigua")
            assertEquals(2, dao.observeActive().first().size)
            dao.setDeleted("antigua", 100)
            dao.setDeleted("reciente", 200)
            assertEquals(listOf("reciente", "antigua"), dao.observeTrash().first().map { it.id })
            dao.deleteTrashedBefore(150)
            assertEquals(listOf("reciente"), dao.observeTrash().first().map { it.id })
            dao.emptyTrash()
            assertEquals(null, dao.get("reciente"))
        } finally {
            database.close()
        }
    }

    @Test
    fun cambiarLaAsociacionConservaLaUbicacionOriginal() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val dao = database.noteDao()
            dao.insert(
                NoteEntity(
                    "n", "aaa", "Libro A", null, "I", "Cita", null, 3, title = "Cita", createdAt = 1, modifiedAt = 1,
                    linkedBookHash = "aaa", linkedBookTitle = "Libro A",
                ),
            )
            assertEquals(true, dao.get("n")?.inOriginalBook)
            dao.updateLink("n", "bbb", "Libro B", null, "II", "cap2.xhtml")
            val moved = dao.get("n")!!
            assertEquals(listOf("aaa", "Libro A", "I", "Cita", "bbb", "II"), with(moved) { listOf(bookHash, bookTitle, chapter, quote, linkedBookHash, linkedChapter) })
            assertEquals(false to 1L, moved.inOriginalBook to moved.modifiedAt)
            dao.updateLink("n", null, null, null, null, null)
            assertEquals(null to "Cita", dao.get("n")?.let { it.linkedBookHash to it.quote })
        } finally {
            database.close()
        }
    }

    @Test
    fun elTituloAutomaticoSoloLlenaUnTituloVacio() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val dao = database.noteDao()
            dao.insert(NoteEntity("n", null, null, null, null, null, null, null, title = "", createdAt = 1, modifiedAt = 1))
            dao.updateContent("n", "Hola", modifiedAt = 3)
            dao.fillTitle("n", "Hola")
            dao.fillTitle("n", "Otro")
            assertEquals("Hola" to 3L, dao.get("n")?.let { it.title to it.modifiedAt })
            // Sin cambios no se toca la fecha.
            dao.updateTitle("n", "Hola", modifiedAt = 9)
            assertEquals(3L, dao.get("n")?.modifiedAt)

            dao.deleteIfEmpty("n")
            assertEquals("n", dao.get("n")?.id)
            dao.insert(NoteEntity("vacia", null, null, null, null, null, null, null, title = "", createdAt = 1, modifiedAt = 1))
            dao.deleteIfEmpty("vacia")
            assertEquals(null, dao.get("vacia"))
        } finally {
            database.close()
        }
    }

    @Test
    fun lasEtiquetasNoSeDuplicanYSeRecuperanConSusNotas() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val notes = database.noteDao()
            val tags = database.tagDao()
            notes.insert(NoteEntity("n", null, null, null, null, null, null, null, title = "", content = "x", createdAt = 1, modifiedAt = 1))
            val id = tags.obtain("Poesía", "poesía")
            assertEquals(id, tags.obtain("POESÍA", "poesía"))
            tags.addToNote(NoteTagEntity("n", id))
            tags.addToNote(NoteTagEntity("n", id))
            assertEquals(listOf("n"), tags.noteIds(id))

            // Eliminar la etiqueta quita sus asociaciones; deshacerlo las devuelve.
            val tag = tags.get(id)!!
            tags.delete(id)
            assertEquals(emptyList<NoteTag>(), tags.observeNoteTags().first())
            tags.restore(tag, listOf("n", "borrada"))
            assertEquals(listOf(NoteTag("n", id, "Poesía")), tags.observeNoteTags().first())

            // Borrar la nota definitivamente quita sus etiquetas, pero no la etiqueta.
            notes.setDeleted("n", 1)
            assertEquals(0, tags.observeAll().first().single().notes)
            notes.deleteForever("n")
            assertEquals(emptyList<String>(), tags.noteIds(id))
            assertEquals(1, tags.observeAll().first().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun lasAccionesPorLoteAfectanSoloALasElegidas() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val notes = database.noteDao()
            val tags = database.tagDao()
            listOf("a", "b", "c").forEach {
                notes.insert(NoteEntity(it, null, null, null, null, null, null, null, title = it, content = "x", createdAt = 1, modifiedAt = 1))
            }
            val uno = tags.obtain("Uno", "uno")
            val dos = tags.obtain("Dos", "dos")
            fun tagsOf(list: List<NoteTag>, id: String) = list.filter { it.noteId == id }.map { it.name }.toSet()

            tags.tagNotes(listOf("a", "b"), listOf(uno), replace = false)
            tags.tagNotes(listOf("b", "c"), listOf(dos), replace = false)
            var links = tags.observeNoteTags().first()
            assertEquals(setOf("Uno", "Dos"), tagsOf(links, "b"))

            // Reemplazar deja solo las elegidas; quitar no toca las otras notas.
            tags.tagNotes(listOf("b"), listOf(uno), replace = true)
            tags.removeFromNotes(listOf("a"), listOf(uno))
            links = tags.observeNoteTags().first()
            assertEquals(emptySet<String>(), tagsOf(links, "a"))
            assertEquals(setOf("Uno"), tagsOf(links, "b"))
            assertEquals(setOf("Dos"), tagsOf(links, "c"))

            notes.setDeletedAll(listOf("a", "b"), 5)
            assertEquals(listOf("c"), notes.observeActive().first().map { it.id })
            notes.deleteForeverAll(listOf("a", "c"))
            assertEquals(null, notes.get("a"))
            assertEquals("c", notes.get("c")?.id)
        } finally {
            database.close()
        }
    }
}
