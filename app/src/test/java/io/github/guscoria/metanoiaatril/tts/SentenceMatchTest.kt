package io.github.guscoria.metanoiaatril.tts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceMatchTest {
    @Test
    fun ignoraEspaciosYGuionesInvisibles() {
        assertTrue(containsMark("—¿Tiene frío?", "—¿Tiene\n  fr\u00ADío? ", before = "Llegó tarde. "))
    }

    @Test
    fun distingueFrasesDistintas() {
        assertFalse(containsMark("Tiene frío.", "Tiene mucho frío.", before = ""))
        assertFalse(containsMark("Tiene mucho frío.", "Tiene frío.", before = ""))
    }

    @Test
    fun encuentraLaFraseDeUnaMarcaQueEmpiezaAMitad() {
        val before = "Llegó tarde. Dijo que el tren "
        assertTrue(containsMark("Dijo que el tren no paró en la estación.", "no paró", before))
        // Las mismas palabras en otra frase del párrafo: lo que las precede no coincide.
        assertFalse(containsMark("El autobús no paró.", "no paró", before))
    }
}
