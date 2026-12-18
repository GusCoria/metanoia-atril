package io.github.guscoria.metanoiaatril.data.highlight

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.readium.r2.shared.publication.Locator

class EnclosesTest {
    // "la casa y la casa": el resaltado cubre la primera "la casa y".
    private val highlight = Locator.Text(before = "Vi ", highlight = "la casa y", after = " la casa roja")

    @Test
    fun unaSeleccionDentroDelResaltadoQuedaDentro() {
        assertTrue(highlight.encloses(Locator.Text(before = "Vi la ", highlight = "casa", after = " y la casa roja")))
        assertTrue(highlight.encloses(highlight))
    }

    @Test
    fun elMismoTextoEnOtroLugarOSaliendoseNoQuedaDentro() {
        // La segunda "casa", fuera del resaltado.
        assertFalse(highlight.encloses(Locator.Text(before = "Vi la casa y la ", highlight = "casa", after = " roja")))
        assertFalse(highlight.encloses(Locator.Text(before = "Vi ", highlight = "la casa y la", after = " casa roja")))
    }

    @Test
    fun entreParrafosLosEspaciosNoImportan() {
        // Readium escribe "\n" en el resaltado y "\n\n  " en el contexto.
        val twoParagraphs = Locator.Text(before = "fin. ", highlight = "almas.\n—Así es", after = " dijo")
        assertTrue(twoParagraphs.encloses(Locator.Text(before = "fin. ", highlight = "almas.", after = "\n\n  —Así es dijo")))
    }
}
