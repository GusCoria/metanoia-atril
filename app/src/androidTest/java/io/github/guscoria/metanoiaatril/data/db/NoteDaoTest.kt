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
        } finally {
            database.close()
        }
    }
}
