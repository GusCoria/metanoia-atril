package io.github.guscoria.metanoiaatril.ui

import io.github.guscoria.metanoiaatril.ui.settings.dictionaryDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DictionaryDateTest {
    @Test
    fun `la fecha de un diccionario`() {
        assertEquals("noviembre de 2026", dictionaryDate("2026-11-26"))
        assertEquals("mayo de 2006", dictionaryDate("2006.5.1"))
        assertEquals("primavera", dictionaryDate("primavera"))
        assertNull(dictionaryDate(""))
    }
}
