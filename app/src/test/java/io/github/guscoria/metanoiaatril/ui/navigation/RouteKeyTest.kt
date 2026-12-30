package io.github.guscoria.metanoiaatril.ui.navigation

import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RouteKeyTest {
    @Test
    fun `las rutas sobreviven a guardarse y restaurarse`() {
        val routes = listOf(
            Route.Library,
            Route.Notes,
            Route.Settings,
            Route.ReadingSettings,
            Route.AppSettings,
            Route.Contact,
            Route.VoiceSettings,
            Route.FontSettings,
            Route.AppFont,
            Route.Dictionaries,
            Route.Backups,
            Route.Restore,
            Route.Trash,
            Route.Stats(),
            Route.Stats(StatsPeriod(LocalDate.of(2026, 1, 1), byYear = true)),
            Route.Pace(StatsPeriod(LocalDate.of(2026, 12, 1), byYear = false)),
            Route.FinishedBooks(StatsPeriod(LocalDate.of(2026, 12, 1), byYear = false)),
            Route.FinishedBooks(StatsPeriod(LocalDate.of(2026, 1, 1), byYear = true)),
            Route.Goals,
            Route.PastGoals,
            Route.Reader(7),
            Route.Reader(7, "0b9e-4c1a"),
            Route.Reader(7, placeId = "0b9e-4c1a"),
            Route.Saved,
            Route.Note("0b9e-4c1a"),
            Route.Note("0b9e-4c1a", isNew = true),
        )
        assertEquals(routes, routes.map { routeOf(it.key()) })
    }
}
