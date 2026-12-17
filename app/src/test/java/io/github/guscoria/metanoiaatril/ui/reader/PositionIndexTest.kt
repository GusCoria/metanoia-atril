package io.github.guscoria.metanoiaatril.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class PositionIndexTest {
    @Test
    fun losExtremosDeLaBarraSonLaPrimeraYLaUltimaPagina() {
        assertEquals(0, positionIndex(0f, 714))
        assertEquals(357, positionIndex(0.5f, 714))
        assertEquals(713, positionIndex(1f, 714))
        assertEquals(0, positionIndex(1f, 1))
    }
}
