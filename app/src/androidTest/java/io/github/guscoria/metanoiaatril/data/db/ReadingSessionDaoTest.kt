package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadingSessionDaoTest {

    @Test
    fun laSesionEnCursoSeActualizaYLaVozVaAparte() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val dao = database.readingSessionDao()
            val read = ReadingSessionEntity("aaa", SessionKind.READ, startedAt = 10, durationMs = 1_000, pages = 1)
            val listened = read.copy(kind = SessionKind.LISTEN, startedAt = 20)
            dao.save(read)
            dao.save(read.copy(durationMs = 5_000, pages = 3))
            dao.save(listened)

            assertEquals(listOf(read.copy(durationMs = 5_000, pages = 3), listened), dao.getAll())
        } finally {
            database.close()
        }
    }

    @Test
    fun losLibrosLeidosIncluyenLosEliminadosYNoLosSoloEscuchados() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AtrilDatabase::class.java).build()
        try {
            val books = database.bookDao()
            val ids = listOf("leido", "eliminado", "escuchado", "nuevo").map { books.insert(BookEntity(0, it, it, null, null, null, null, StorageLocation.PRIVATE, "file:///$it", 1)) }
            books.updatePosition(ids[0], "{}", progression = 0.1, readAt = 20)
            books.updatePosition(ids[1], "{}", progression = 0.1, readAt = 30)
            books.markDeleted(ids[1], deletedAt = 40)
            val session = ReadingSessionEntity("leido", SessionKind.READ, startedAt = 10, durationMs = 1_000, pages = 1)
            listOf(session, session.copy(bookHash = "eliminado"), session.copy(bookHash = "escuchado", kind = SessionKind.LISTEN), session.copy(bookHash = "sin ficha"))
                .forEach { database.readingSessionDao().save(it) }

            assertEquals(listOf("eliminado", "leido"), books.observeRead().first().map { it.contentHash })
        } finally {
            database.close()
        }
    }
}
