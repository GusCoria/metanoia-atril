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
class HighlightDaoTest {

    @Test
    fun cadaLibroVeSusResaltadosEnOrdenDeCreacion() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val dao = database.highlightDao()
            fun highlight(id: String, book: String, createdAt: Long) =
                HighlightEntity(id, book, "{}", "texto", 0, null, null, createdAt, createdAt)
            dao.insert(highlight("nuevo", "a", 2))
            dao.insert(highlight("viejo", "a", 1))
            dao.insert(highlight("otro", "b", 3))
            assertEquals(listOf("viejo", "nuevo"), dao.observeForBook("a").first().map { it.id })
        } finally {
            database.close()
        }
    }
}
