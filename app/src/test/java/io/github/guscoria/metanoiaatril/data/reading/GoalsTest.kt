package io.github.guscoria.metanoiaatril.data.reading

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalsTest {
    @Test
    fun `las pasadas van por años, lo mas nuevo arriba, y sin el mes ni el año en curso`() {
        val goals = Goals(
            mapOf(
                Goal(false, year(2026)) to 24,
                Goal(true, year(2028)) to 0,
                Goal(false, month(2026, 12)) to 2,
                Goal(true, month(2026, 12)) to 10,
                Goal(true, month(2027, 2)) to 10,
                Goal(false, month(2027, 1)) to 3,
                Goal(false, month(2028, 3)) to 3,
            ),
        )
        assertEquals(listOf(year(2026), month(2026, 12)), goals.past(LocalDate.of(2027, 1, 31)))
        assertEquals(
            "La del año vale también para el siguiente",
            listOf(year(2027), month(2027, 2), month(2027, 1), year(2026), month(2026, 12)),
            goals.past(LocalDate.of(2028, 3, 31)),
        )
        assertEquals(emptyList<StatsPeriod>(), goals.past(LocalDate.of(2026, 12, 31)))
    }

    private fun month(year: Int, month: Int) = StatsPeriod(LocalDate.of(year, month, 1), byYear = false)

    private fun year(year: Int) = StatsPeriod(LocalDate.of(year, 1, 1), byYear = true)
}
