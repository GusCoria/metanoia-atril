package io.github.guscoria.metanoiaatril.tts

import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SameLanguageTest {
    @Test
    fun `ignora la region y acepta codigos de tres letras`() {
        assertTrue(isSameLanguage(Locale.forLanguageTag("es-MX"), Locale.forLanguageTag("es-ES")))
        assertTrue(isSameLanguage(Locale("spa", "ESP"), Locale.forLanguageTag("es")))
    }

    @Test
    fun `distingue idiomas y no falla con codigos desconocidos`() {
        assertFalse(isSameLanguage(Locale.forLanguageTag("es"), Locale.forLanguageTag("en")))
        assertFalse(isSameLanguage(Locale("xx"), Locale("qq")))
    }
}
