package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.data.settings.AppTextSize
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import io.github.guscoria.metanoiaatril.ui.reader.palette
import kotlin.math.sqrt

/**
 * Tema de toda la app: sigue al tema de lectura elegido (decisión del 2026-12-17, docs/08). Biblioteca, barras,
 * panel y diálogos comparten así los colores de la página del libro. Sustituye al color dinámico del sistema.
 */
@Composable
fun MetanoiaAtrilTheme(theme: ReaderTheme, font: ReaderFont, textSize: AppTextSize, content: @Composable () -> Unit) {
    val family = appFontFamily(font)
    MaterialTheme(colorScheme = theme.colorScheme(), typography = remember(family, textSize) { atrilTypography(family, textSize.scale) }, content = content)
}

/** Color de acento de cada tema: botones, selección y progreso. */
internal val ReaderTheme.accent: Color
    get() = when (this) {
        ReaderTheme.INK -> Color(0xFF24476B)
        ReaderTheme.INK_NIGHT -> Color(0xFF8FB4D9)
        ReaderTheme.WAX -> Color(0xFF8C2F26)
        ReaderTheme.WAX_NIGHT -> Color(0xFFE5917A)
        ReaderTheme.WALNUT -> Color(0xFF7A4E24)
        ReaderTheme.WALNUT_NIGHT -> Color(0xFFD9A25F)
        ReaderTheme.LIGHT -> Color(0xFF3F5AA9)
        ReaderTheme.DARK -> Color(0xFFA8C0FF)
        ReaderTheme.SEPIA -> Color(0xFF875B32)
        ReaderTheme.BLACK -> Color(0xFF9FB4FF)
        ReaderTheme.CREAM -> Color(0xFF7A5230)
        ReaderTheme.SLATE -> Color(0xFF9CC3E6)
        ReaderTheme.GREEN -> Color(0xFF2E6B3A)
        ReaderTheme.AMBER -> Color(0xFFFFB74D)
    }

/** Filo de las hojas que flotan sobre el libro: sobre negro puro no se ve su sombra (docs/08, M-36). En los demás temas, null. */
@Composable
internal fun sheetEdge(): BorderStroke? {
    val colors = MaterialTheme.colorScheme
    return if (colors.background == Color.Black) BorderStroke(1.dp, colors.outlineVariant) else null
}

/** Esquema Material 3 derivado de fondo, texto y acento, mezclándolos para los tonos intermedios. */
internal fun ReaderTheme.colorScheme(): ColorScheme {
    val palette = palette
    val background = Color(palette.background)
    val text = Color(palette.text)
    val accent = accent
    // Sobre negro puro, una mezcla pequeña sigue siendo negro y las hojas se perdían (docs/08, M-36): la raíz la aclara.
    val black = background == Color.Black
    fun lift(amount: Float) = if (black) sqrt(amount) else amount
    fun tint(amount: Float) = lerp(background, text, lift(amount))
    val base = if (palette.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = background,
        primaryContainer = lerp(background, accent, lift(0.22f)),
        onPrimaryContainer = text,
        secondary = accent,
        onSecondary = background,
        secondaryContainer = lerp(background, accent, lift(0.16f)),
        onSecondaryContainer = text,
        tertiary = accent,
        onTertiary = background,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = tint(0.08f),
        // El fondo de «Gris pizarra» es más claro: con 0,75 el texto secundario no llegaba a 4,5 en hojas y diálogos (M-37).
        onSurfaceVariant = lerp(background, text, if (this == ReaderTheme.SLATE) 0.8f else 0.75f),
        surfaceTint = accent,
        surfaceBright = tint(0.06f),
        surfaceDim = tint(0.02f),
        surfaceContainerLowest = background,
        surfaceContainerLow = tint(if (black) 0.05f else 0.03f),
        surfaceContainer = tint(0.05f),
        surfaceContainerHigh = tint(0.08f),
        surfaceContainerHighest = tint(0.11f),
        inverseSurface = text,
        inverseOnSurface = background,
        inversePrimary = lerp(accent, background, 0.4f),
        outline = tint(0.45f),
        outlineVariant = tint(0.18f),
        scrim = Color.Black,
    )
}
