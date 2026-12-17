package io.github.guscoria.metanoiaatril.tts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceMatchTest {
    @Test
    fun ignoraEspaciosYGuionesInvisibles() {
        assertTrue(isSameSentence("—¿Tiene frío?", "—¿Tiene\n  fr\u00ADío? "))
    }

    @Test
    fun distingueFrasesDistintas() {
        assertFalse(isSameSentence("Tiene frío.", "Tiene mucho frío."))
    }
}
