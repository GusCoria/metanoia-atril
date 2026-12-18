package io.github.guscoria.metanoiaatril.ui.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelOnTopTest {
    // Capa de 2000 px y hoja de 500: abajo tapa de 1500 en adelante, arriba hasta 500.
    @Test
    fun laHojaSeVaArribaSoloSiAbajoTapaMas() {
        assertFalse(panelOnTop(top = 600f, bottom = 700f, height = 2000f, panel = 500f))
        assertTrue(panelOnTop(top = 1800f, bottom = 1850f, height = 2000f, panel = 500f))
        // Selección de toda la página: tapa menos abajo (100 px) que arriba (400 px).
        assertFalse(panelOnTop(top = 100f, bottom = 1600f, height = 2000f, panel = 500f))
    }
}
