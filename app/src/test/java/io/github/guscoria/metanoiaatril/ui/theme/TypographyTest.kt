package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Test

/** Letra de la app (docs/08, M-25). */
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
}
