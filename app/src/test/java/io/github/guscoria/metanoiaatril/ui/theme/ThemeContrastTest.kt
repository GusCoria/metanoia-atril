package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contraste WCAG 2.1 de los colores generados para toda la app (docs/08: tema global). */
class ThemeContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (max(la, lb) / min(la, lb)).toDouble()
    }

    private fun check(theme: ReaderTheme, name: String, fg: Color, bg: Color, minimum: Double) {
        val ratio = contrast(fg, bg)
        assertTrue("$theme: $name tiene contraste ${"%.2f".format(ratio)} (< $minimum)", ratio >= minimum)
    }

    @Test
    fun `el texto es legible en todos los temas`() {
        ReaderTheme.entries.forEach { theme ->
            val s = theme.colorScheme()
            check(theme, "texto/fondo", s.onBackground, s.background, 4.5)
            check(theme, "texto/contenedor alto", s.onSurface, s.surfaceContainerHigh, 4.5)
            check(theme, "texto secundario", s.onSurfaceVariant, s.background, 4.5)
            check(theme, "texto secundario en una hoja", s.onSurfaceVariant, s.surfaceContainer, 4.5)
            check(theme, "texto secundario en un diálogo", s.onSurfaceVariant, s.surfaceContainerHigh, 4.5)
            check(theme, "botón de texto en un diálogo", s.primary, s.surfaceContainerHigh, 4.5)
            check(theme, "aviso de error en un diálogo", s.error, s.surfaceContainerHigh, 4.5)
            check(theme, "texto en contenedor primario", s.onPrimaryContainer, s.primaryContainer, 4.5)
        }
    }

    /** Con fondo negro puro, las hojas salían del mismo negro (docs/08, M-36). Los mínimos son los de los demás temas. */
    @Test
    fun `las hojas y sus lineas se distinguen del fondo en todos los temas`() {
        ReaderTheme.entries.forEach { theme ->
            val s = theme.colorScheme()
            check(theme, "hoja/fondo", s.surfaceContainer, s.background, 1.08)
            check(theme, "diálogo/fondo", s.surfaceContainerHigh, s.background, 1.15)
            check(theme, "línea/hoja", s.outlineVariant, s.surfaceContainer, 1.3)
            check(theme, "elegido/hoja", s.secondaryContainer, s.surfaceContainer, 1.1)
        }
    }

    @Test
    fun `los elementos interactivos se distinguen en todos los temas`() {
        ReaderTheme.entries.forEach { theme ->
            val s = theme.colorScheme()
            check(theme, "acento/fondo", s.primary, s.background, 3.0)
            check(theme, "texto sobre acento", s.onPrimary, s.primary, 3.0)
        }
    }
}
