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
    fun `una meta cuenta el mes o el año en curso, y la voz solo si se suma`() {
        val stats = ReadingStats(
            listOf(
                session("2026-12-05T10:00", minutes = 599, pages = 1),
                session("2026-12-06T10:00", minutes = 1, pages = 0, kind = SessionKind.LISTEN),
                session("2026-11-30T23:59", minutes = 60, pages = 1),
            ),
            listOf(finished("2026-12-10T12:00", 2), finished("2026-12-01T12:00", 1), finished("2026-03-31T23:59", 1)),
            zone,
        )
        val today = LocalDate.of(2026, 12, 29)
        fun goal(kind: GoalKind, target: Int, sum: Boolean = false, day: LocalDate = today) = stats.progress(kind, target, day, sum)

        assertFalse("Falta un minuto", goal(GoalKind.TIME_MONTH, 10).met)
        assertTrue(goal(GoalKind.TIME_MONTH, 10, sum = true).met)
        assertEquals(minutes(659), goal(GoalKind.TIME_YEAR, 120).done)
        assertTrue(goal(GoalKind.BOOKS_MONTH, 2).met)
        assertEquals(0.25f, goal(GoalKind.BOOKS_YEAR, 12).fraction)
        assertEquals("Si te pasas, la barra se queda llena", 3L to 1f, goal(GoalKind.BOOKS_YEAR, 2).run { done to fraction })
        assertEquals("Con el mes nuevo empieza de cero", 0L to 0f, goal(GoalKind.BOOKS_MONTH, 2, day = LocalDate.of(2027, 1, 1)).run { done to fraction })
    }

    private fun minutes(n: Int) = n * 60_000L

    private fun time(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun session(start: String, minutes: Int, pages: Int, kind: SessionKind = SessionKind.READ) =
        ReadingSessionEntity("h1", kind, time(start), minutes(minutes), pages)

    private fun finished(at: String, number: Int) =
        FinishedBook(BookEntity(1, "h1", "Niebla", null, null, null, null, StorageLocation.PRIVATE, "", 1), time(at), number)
}
