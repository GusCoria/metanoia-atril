package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Test

/** Letra de la app (docs/08, M-25 y M-41). */
class TypographyTest {

    private fun Typography.titles() = listOf(headlineMedium, headlineSmall, titleLarge, titleMedium)

    private fun Typography.texts() = listOf(
        displayLarge, displayMedium, displaySmall, headlineLarge, titleSmall, bodyLarge, bodyMedium, bodySmall, labelLarge, labelMedium, labelSmall,
    )

    @Test
    fun `la letra elegida llega a todos los estilos`() {
        val chosen = atrilTypography(FontFamily.Serif)
        assertEquals(setOf(FontFamily.Serif), (chosen.titles() + chosen.texts()).map { it.fontFamily }.toSet())
    }

    @Test
    fun `De Atril solo cambia los titulos`() {
        val atril = atrilTypography(null)
        assertEquals(setOf(Newsreader), atril.titles().map { it.fontFamily }.toSet())
        assertEquals(Typography().texts(), atril.texts())
    }

    @Test
    fun `el tamaño elegido llega a todos los estilos`() {
        val normal = atrilTypography(null).run { titles() + texts() }
        val large = atrilTypography(null, scale = 1.3f).run { titles() + texts() }
        normal.zip(large).forEach { (before, after) ->
            assertEquals(before.fontSize.value * 1.3f, after.fontSize.value, 0.01f)
            assertEquals(before.lineHeight.value * 1.3f, after.lineHeight.value, 0.01f)
        }
    }
}
