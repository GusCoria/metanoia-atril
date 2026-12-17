package io.github.guscoria.metanoiaatril.data.note

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTextTest {
    @Test
    fun `el titulo es la cita corta sin saltos de linea`() {
        assertEquals("La heroica ciudad dormía la siesta.", quoteTitle("  La heroica ciudad\n dormía   la siesta.  "))
    }

    @Test
    fun `el titulo largo se corta en una palabra y no pasa de 50 caracteres`() {
        val title = quoteTitle("En un lugar de la Mancha, de cuyo nombre no quiero acordarme, no ha mucho tiempo")
        assertEquals("En un lugar de la Mancha, de cuyo nombre no…", title)
        assertTrue(title.length <= 50)
        assertEquals(50, quoteTitle("a".repeat(80)).length)
    }

    @Test
    fun `la cita omite los datos que faltan`() {
        assertEquals("Texto.\n— Leopoldo Alas, La Regenta", quotation(" Texto. ", "Leopoldo Alas", "La Regenta"))
        assertEquals("Texto.\n— La Regenta", quotation("Texto.", null, "La Regenta"))
        assertEquals("Texto.\n— Leopoldo Alas", quotation("Texto.", "Leopoldo Alas", " "))
        assertEquals("Texto.", quotation("Texto.", null, null))
    }
}
