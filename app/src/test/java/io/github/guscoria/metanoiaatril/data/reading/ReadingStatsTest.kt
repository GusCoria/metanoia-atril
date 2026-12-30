package io.github.guscoria.metanoiaatril.data.reading

import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionEntity
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingStatsTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val december = StatsPeriod.of(LocalDate.of(2026, 12, 29), byYear = false)
    private val year = StatsPeriod.of(LocalDate.of(2026, 12, 29), byYear = true)

    @Test
    fun `lo escuchado va aparte y la medianoche no parte una sesion`() {
        val stats = ReadingStats(
            listOf(
                session("2026-12-31T23:50", minutes = 30, pages = 12),
                session("2026-12-31T10:00", minutes = 5, pages = 2),
                session("2026-12-01T00:00", minutes = 10, pages = 90, kind = SessionKind.LISTEN),
                session("2026-11-30T23:59", minutes = 7, pages = 3),
                session("2027-01-01T00:00", minutes = 9, pages = 4),
            ),
            emptyList(),
            zone,
        )
        val month = stats.of(december)

        assertEquals(ReadingTime(minutes(35), minutes(10)), month.time)
        assertEquals("Las páginas de la voz no cuentan", 14, month.pages)
        assertEquals(31, month.days.size)
        assertEquals(ReadingTime(0, minutes(10)), month.days.first())
        assertEquals(ReadingTime(minutes(35), 0), month.days.last())
        assertEquals(ReadingTime(minutes(42), minutes(10)), stats.of(year).time)
        assertEquals(LocalDate.of(2026, 11, 30), stats.firstDay)
    }

    @Test
    fun `una relectura cuenta otra vez, en su mes`() {
        val stats = ReadingStats(emptyList(), listOf(finished("2026-12-10T12:00", 2), finished("2026-12-01T12:00", 1), finished("2026-03-31T23:59", 1)), zone)

        assertEquals(3, stats.of(year).finished)
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 2), stats.of(year).months)
        assertEquals(2, stats.of(december).finished)
        assertEquals(listOf(2, 1), stats.finishedIn(december).map { it.number })
    }

    @Test
    fun `sin nada no hay primer dia, y febrero tiene los suyos`() {
        val stats = ReadingStats(emptyList(), emptyList(), zone)
        assertNull(stats.firstDay)
        assertEquals(29, stats.of(StatsPeriod.of(LocalDate.of(2028, 2, 29), byYear = false)).days.size)
    }

    @Test
    fun `una meta cuenta su mes o su año, y la voz solo si se suma`() {
        val stats = ReadingStats(
            listOf(
                session("2026-12-05T10:00", minutes = 599, pages = 1),
                session("2026-12-06T10:00", minutes = 1, pages = 0, kind = SessionKind.LISTEN),
                session("2026-11-30T23:59", minutes = 60, pages = 1),
            ),
            listOf(finished("2026-12-10T12:00", 2), finished("2026-12-01T12:00", 1), finished("2026-03-31T23:59", 1)),
            zone,
        )
        val month = stats.of(december)
        val year = stats.of(year)

        assertFalse("Falta un minuto", month.progress(ofTime = true, 10, sumListening = false).met)
        assertTrue(month.progress(ofTime = true, 10, sumListening = true).met)
        assertEquals(minutes(659), year.progress(ofTime = true, 120, sumListening = false).done)
        assertTrue(month.progress(ofTime = false, 2, sumListening = false).met)
        assertEquals(0.25f, year.progress(ofTime = false, 12, sumListening = false).fraction)
        assertEquals("Si te pasas, la barra se queda llena", 3L to 1f, year.progress(ofTime = false, 2, sumListening = false).run { done to fraction })
    }

    @Test
    fun `el ritmo sale de lo leido, y las palabras solo de los libros contados`() {
        val stats = ReadingStats(
            listOf(
                session("2026-12-05T10:00", minutes = 10, pages = 5),
                session("2026-12-06T10:00", minutes = 10, pages = 0),
                session("2026-12-07T10:00", minutes = 40, pages = 3, kind = SessionKind.LISTEN),
                session("2026-12-08T10:00", minutes = 25, pages = 5, book = "h2"),
                session("2026-12-09T10:00", minutes = 3, pages = 0, book = "h3"),
                // Hojear, a tres segundos por página: ni cuenta ni sale en la lista.
                session("2026-12-10T10:00", minutes = 1, pages = 20),
                session("2026-12-11T10:00", minutes = 1, pages = 20, book = "h4"),
            ),
            emptyList(),
            zone,
        )
        val half = BookWords(mapOf("h1" to 400.0))
        val all = BookWords(mapOf("h1" to 400.0, "h2" to 250.0), complete = true)

        assertEquals("Quedan libros por contar", Pace(minutes(48) / 10, 100, counting = true), stats.pace(december, half))
        assertEquals("El tercero no se pudo contar", Pace(minutes(48) / 10, 72, counting = false), stats.pace(december, all))
        assertEquals(Pace(minutes(5), 50, counting = false), stats.pace(december, all, "h2"))
        assertEquals("Un rato sin pasar página no es un ritmo", Pace(null, null, counting = false), stats.pace(december, all, "h3"))
        assertEquals(listOf("h2", "h1"), stats.booksReadIn(december))
        assertEquals(Pace(null, null, counting = false), stats.pace(StatsPeriod(LocalDate.of(2027, 1, 1), byYear = false), BookWords()))
    }

    private fun minutes(n: Int) = n * 60_000L

    private fun time(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun session(start: String, minutes: Int, pages: Int, kind: SessionKind = SessionKind.READ, book: String = "h1") =
        ReadingSessionEntity(book, kind, time(start), minutes(minutes), pages)

    private fun finished(at: String, number: Int) =
        FinishedBook(BookEntity(1, "h1", "Niebla", null, null, null, null, StorageLocation.PRIVATE, "", 1), time(at), number)
}
