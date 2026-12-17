package io.github.guscoria.metanoiaatril.data.book

import org.junit.Assert.assertEquals
import org.junit.Test

class CoverSizeTest {

    @Test
    fun `reduce conservando la proporción`() {
        assertEquals(400 to 600, fitWithin(800, 1200, 400, 600))
        assertEquals(400 to 200, fitWithin(1600, 800, 400, 600))
    }

    @Test
    fun `no amplía una portada pequeña`() {
        assertEquals(100 to 150, fitWithin(100, 150, 400, 600))
    }

    @Test
    fun `nunca devuelve cero`() {
        assertEquals(400 to 1, fitWithin(10_000, 1, 400, 600))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza dimensiones inválidas`() {
        fitWithin(0, 100, 400, 600)
    }
}
