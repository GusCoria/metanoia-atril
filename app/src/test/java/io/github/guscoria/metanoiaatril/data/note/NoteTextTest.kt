package io.github.guscoria.metanoiaatril.data.note

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTextTest {
    @Test
    fun `el titulo son las primeras ocho palabras sin saltos de linea`() {
        assertEquals("La heroica ciudad dormía la siesta.", autoTitle("\n  La heroica ciudad\n dormía   la siesta.  "))
        assertEquals("En un lugar de la Mancha, de cuyo", autoTitle("En un lugar de la Mancha, de cuyo nombre no quiero acordarme"))
    }

    @Test
    fun `el titulo no pasa de 50 caracteres ni corta palabras`() {
        val title = autoTitle("Extraordinariamente desproporcionadas circunstancias incomprensiblemente enrevesadas")
        assertEquals("Extraordinariamente desproporcionadas", title)
        assertTrue(title.length <= 50)
        assertEquals(50, autoTitle("a".repeat(80)).length)
        assertEquals("", autoTitle("   "))
    }

    @Test
    fun `la cita omite los datos que faltan`() {
        assertEquals("Texto.\n— Leopoldo Alas, La Regenta", quotation(" Texto. ", "Leopoldo Alas", "La Regenta"))
        assertEquals("Texto.\n— La Regenta", quotation("Texto.", null, "La Regenta"))
        assertEquals("Texto.\n— Leopoldo Alas", quotation("Texto.", "Leopoldo Alas", " "))
        assertEquals("Texto.", quotation("Texto.", null, null))
    }

    @Test
    fun `las etiquetas se normalizan sin distinguir mayusculas`() {
        assertEquals("Mi etiqueta", normalizeTag("  Mi \t  etiqueta "))
        assertEquals(tagKey(" MI  Etiqueta"), tagKey("mi etiqueta"))
        assertEquals("", normalizeTag("   "))
    }
}
