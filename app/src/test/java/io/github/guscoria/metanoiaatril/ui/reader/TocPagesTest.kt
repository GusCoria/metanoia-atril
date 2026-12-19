package io.github.guscoria.metanoiaatril.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class TocPagesTest {
    private val positions = listOf("portada", "uno", "uno", "dos", "dos")

    @Test
    fun `solo la primera entrada de cada archivo lleva pagina`() {
        assertEquals(listOf(2, null, 4, null), tocPages(listOf("uno", "uno", "dos", "falta"), positions))
    }

    @Test
    fun `sin posiciones calculadas no hay paginas`() {
        assertEquals(listOf(null, null), tocPages(listOf("uno", "dos"), emptyList()))
    }

    @Test
    fun `el capitulo actual es el ultimo que empieza en la pagina o antes`() {
        val pages = listOf(2, null, 4, null)
        assertEquals(-1, currentTocEntry(pages, null))
        assertEquals(-1, currentTocEntry(pages, 1))
        assertEquals(0, currentTocEntry(pages, 3))
        assertEquals(2, currentTocEntry(pages, 5))
    }
}
