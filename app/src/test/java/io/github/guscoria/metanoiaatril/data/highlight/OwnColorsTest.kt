package io.github.guscoria.metanoiaatril.data.highlight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OwnColorsTest {

    @Test
    fun `el codigo ida y vuelta, siempre opaco`() {
        assertEquals("9FD3C7", colorCode(0xFF9FD3C7.toInt()))
        assertEquals("00000A", colorCode(0xFF00000A.toInt()))
        assertEquals(0xFF9FD3C7.toInt(), colorOf("9fd3c7"))
    }

    @Test
    fun `la lista se guarda y se lee, con los cinco mas nuevos`() {
        assertEquals(emptyList<Int>(), ownColorsOf(null))
        assertEquals(emptyList<Int>(), ownColorsOf(emptyList<Int>().toSetting()))
        assertEquals("000002,000003,000004,000005,000006", (1..6).map { colorOf("00000$it") }.toSetting())
        assertThrows(NumberFormatException::class.java) { ownColorsOf("rojo") }
    }

    @Test
    fun `al restaurar se quedan los de aqui, y los de la copia ocupan el sitio libre`() {
        assertEquals("00000A,000001,000002", mergedOwnColors(here = "000001,000002", copy = "000001,00000A"))
        // Solo caben dos de la copia: los más nuevos.
        assertEquals("00000B,00000C,000001,000002,000003", mergedOwnColors(here = "000001,000002,000003", copy = "00000A,00000B,00000C"))
        assertEquals("000001", mergedOwnColors(here = "000001", copy = null))
    }
}
