package io.github.guscoria.metanoiaatril.data.highlight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.readium.r2.shared.publication.Locator

class JoinedWithTest {
    private fun at(before: String, highlight: String, after: String) = Locator.Text(before, highlight, after)

    // "Fin de una página. Principio de la otra." partido entre dos páginas.
    private val first = at("Texto. ", "Fin de una página.", "\n  Principio de la otra. Más")
    private val second = at("Texto. Fin de una página.\n  ", "Principio de la otra.", " Más")

    @Test
    fun dosFragmentosSeguidosSeUnenConElContextoDeLosExtremos() {
        val joined = first.joinedWith(second)!!
        assertEquals(Locator.Text("Texto. ", "Fin de una página.\n  Principio de la otra.", " Más"), joined)
    }

    @Test
    fun conPuntuacionEnMedioTambienSeUnen() {
        val end = at("cuatro mil ", "almas", "…\n\n  —Así es, se llamaba")
        val start = at("cuatro mil almas…\n\n  —", "Así", " es, se llamaba")
        assertEquals("almas…\n\n  —Así", end.joinedWith(start)!!.highlight)
    }

    @Test
    fun separadosPorTextoOAlReves_noSeUnen() {
        assertNull(first.joinedWith(at("Texto. Fin de una página.\n  Principio ", "de la otra.", " Más")))
        assertNull(second.joinedWith(first))
    }

    @Test
    fun conservaElEspacioQueLaPrimeraSeleccionTraeAlFinal() {
        // Al arrastrar el tirador hasta el final de la página, la selección suele llevarse el espacio de después.
        val end = at("la ", "casa ", "y el perro")
        val start = at("la casa ", "y el", " perro")
        assertEquals("casa y el", end.joinedWith(start)!!.highlight)
    }
}
