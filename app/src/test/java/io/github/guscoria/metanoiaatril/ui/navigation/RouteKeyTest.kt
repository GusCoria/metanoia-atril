package io.github.guscoria.metanoiaatril.ui.navigation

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
