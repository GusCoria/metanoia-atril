package io.github.guscoria.metanoiaatril.ui.reader

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType

/** Instrumentada: las direcciones de Readium son de Android. */
@RunWith(AndroidJUnit4::class)
class SavedPlacesTest {
    @Test
    fun enOrdenDePaginaYLaCintaAntesQueLosResaltadosDeLaSuya() {
        fun place(id: String, page: Int, progression: Double, color: Int? = null) = SavedPlace(
            id, Locator(Url("1.xhtml")!!, MediaType.XHTML, locations = Locator.Locations(progression = progression)), id, null, page, color,
        )
        val places = listOf(
            place("resaltado 78", 78, 0.2, color = 1),
            place("cinta 78", 78, 0.2),
            place("cinta 100", 100, 0.1),
            place("resaltado 18", 18, 0.5, color = 1),
            // La misma página del libro puede ocupar dos pantallas.
            place("cinta 78, segunda pantalla", 78, 0.3),
        )
        assertEquals(listOf("resaltado 18", "cinta 78", "resaltado 78", "cinta 78, segunda pantalla", "cinta 100"), places.inPageOrder().map { it.id })
    }
}
