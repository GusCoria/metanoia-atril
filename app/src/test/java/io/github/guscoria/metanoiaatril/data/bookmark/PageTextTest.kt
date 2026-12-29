package io.github.guscoria.metanoiaatril.data.bookmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTextTest {
    @Test
    fun `quita los guiones ocultos y los saltos del archivo`() {
        assertEquals("En esto descubrieron treinta", pageText("  En esto\n    descu\u00ADbrieron\ttreinta \n"))
        assertEquals("", pageText(" \n "))
    }

    @Test
    fun `lo largo se corta entre palabras`() {
        val text = pageText("molinos, ".repeat(60))
        assertTrue(text, text.endsWith("molinos…") && text.length <= 201)
        // Una sola palabra enorme no se queda en nada.
        assertEquals(201, pageText("a".repeat(500)).length)
    }
}
