package io.github.guscoria.metanoiaatril.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** En el emulador: las palabras las pone Android (MeasureFormat), que no está en las pruebas del ordenador. */
@RunWith(AndroidJUnit4::class)
class SpokenTimeTest {

    @Test
    fun losTiemposSeDicenConPalabras() {
        assertEquals(
            listOf("0 minutos", "1 minuto", "1 hora", "1 hora y 5 minutos", "2 horas y 50 minutos", "120 horas"),
            listOf(0, 1, 60, 65, 170, 7200).map(::spokenTime),
        )
        assertEquals(listOf("45 segundos", "1 minuto y 43 segundos", "2 minutos"), listOf(45, 103, 120).map(::spokenPace))
    }
}
