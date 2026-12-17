package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class BirdTintTest {

    @Test
    fun `el negro toma el color oscuro, el blanco el claro y la transparencia no cambia`() {
        val dark = Color(0xFF24476B)
        val light = Color(0xFFFBF7EE)
        val m = duotone(dark, light)

        fun output(row: Int, gray: Float, alpha: Float) =
            (0..2).sumOf { (m[row, it] * gray).toDouble() } + m[row, 3] * alpha + m[row, 4]

        listOf(dark.red to light.red, dark.green to light.green, dark.blue to light.blue).forEachIndexed { row, (d, l) ->
            assertEquals(d * 255.0, output(row, gray = 0f, alpha = 255f), 0.01)
            assertEquals(l * 255.0, output(row, gray = 255f, alpha = 255f), 0.01)
        }
        assertEquals(128.0, output(3, gray = 255f, alpha = 128f), 0.01)
    }
}
