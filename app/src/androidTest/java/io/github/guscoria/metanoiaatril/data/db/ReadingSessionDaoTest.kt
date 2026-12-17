package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
}
