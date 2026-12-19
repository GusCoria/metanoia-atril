package io.github.guscoria.metanoiaatril.data.book

import org.junit.Assert.assertEquals
import org.junit.Test

class BookMoverTest {
    @Test
    fun theFileNameComesFromTheTitleWithoutForbiddenCharacters() {
        assertEquals("El idiota.epub", epubFileName("El idiota"))
        assertEquals("¿Quién mató a Palomino Molero.epub", epubFileName("¿Quién mató a Palomino Molero?"))
        assertEquals("Ser y tiempo I II.epub", epubFileName("Ser y tiempo: I/II"))
        assertEquals("a b.epub", epubFileName("../a\nb..."))
        assertEquals("libro.epub", epubFileName("???"))
        assertEquals(85, epubFileName("x".repeat(300)).length)
    }
}
