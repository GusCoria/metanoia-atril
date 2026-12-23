package io.github.guscoria.metanoiaatril.ui.reader

import io.github.guscoria.metanoiaatril.data.settings.ColumnMode
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Color
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi

/** Colores de un tema del lector (ARGB). */
data class ReaderPalette(val background: Int, val text: Int, val isDark: Boolean)

val ReaderTheme.palette: ReaderPalette
    get() = when (this) {
        ReaderTheme.INK -> ReaderPalette(0xFFFBF7EE.toInt(), 0xFF1F2733.toInt(), isDark = false)
        ReaderTheme.INK_NIGHT -> ReaderPalette(0xFF14191F.toInt(), 0xFFE6E0D2.toInt(), isDark = true)
        ReaderTheme.WAX -> ReaderPalette(0xFFFAF5EA.toInt(), 0xFF2B2622.toInt(), isDark = false)
        ReaderTheme.WAX_NIGHT -> ReaderPalette(0xFF1C1815.toInt(), 0xFFEADFCB.toInt(), isDark = true)
        ReaderTheme.WALNUT -> ReaderPalette(0xFFF5EFE3.toInt(), 0xFF2E2418.toInt(), isDark = false)
        ReaderTheme.WALNUT_NIGHT -> ReaderPalette(0xFF1A1510.toInt(), 0xFFE9DCC3.toInt(), isDark = true)
        ReaderTheme.LIGHT -> ReaderPalette(0xFFFFFFFF.toInt(), 0xFF1B1B1B.toInt(), isDark = false)
        ReaderTheme.DARK -> ReaderPalette(0xFF1E1E1E.toInt(), 0xFFE2E2E2.toInt(), isDark = true)
        ReaderTheme.SEPIA -> ReaderPalette(0xFFFAF4E8.toInt(), 0xFF3C2F23.toInt(), isDark = false)
        ReaderTheme.BLACK -> ReaderPalette(0xFF000000.toInt(), 0xFFCFCFCF.toInt(), isDark = true)
        ReaderTheme.CREAM -> ReaderPalette(0xFFFFF8E7.toInt(), 0xFF3B2F2F.toInt(), isDark = false)
        ReaderTheme.SLATE -> ReaderPalette(0xFF3A3F44.toInt(), 0xFFD8DCDF.toInt(), isDark = true)
        ReaderTheme.GREEN -> ReaderPalette(0xFFE3EFD9.toInt(), 0xFF1F2A1F.toInt(), isDark = false)
        ReaderTheme.AMBER -> ReaderPalette(0xFF000000.toInt(), 0xFFFFB74D.toInt(), isDark = true)
    }

/**
 * Traduce los ajustes de la app a preferencias de Readium.
 * Los márgenes del usuario no van aquí: se aplican con el relleno del contenedor en los cuatro lados (D-LEC-3).
 * Se conserva el margen interno de Readium: separa las columnas, y sin él el contenido que desborda una página
 * (p. ej. una tabla ancha) asoma por el borde de la siguiente.
 */
@OptIn(ExperimentalReadiumApi::class)
fun ReaderSettings.toEpubPreferences(): EpubPreferences {
    val palette = theme.palette
    return EpubPreferences(
        backgroundColor = Color(palette.background),
        textColor = Color(palette.text),
        // La base clara u oscura decide el filtro de imágenes y los colores secundarios de Readium.
        theme = if (palette.isDark) Theme.DARK else Theme.LIGHT,
        fontSize = fontSize,
        fontFamily = readiumFamily(font),
        lineHeight = lineHeight,
        paragraphSpacing = paragraphSpacing,
        paragraphIndent = paragraphIndent,
        letterSpacing = letterSpacing,
        wordSpacing = wordSpacing,
        publisherStyles = publisherStyles,
        textAlign = if (justify) TextAlign.JUSTIFY else TextAlign.START,
        hyphens = hyphenate,
        columnCount = when (columns) {
            ColumnMode.AUTO -> ColumnCount.AUTO
            ColumnMode.ONE -> ColumnCount.ONE
            ColumnMode.TWO -> ColumnCount.TWO
        },
        scroll = scroll,
        pageMargins = READIUM_PAGE_MARGINS,
    )
}

private const val READIUM_PAGE_MARGINS = 1.0

private fun readiumFamily(font: String): FontFamily? = when (font) {
    ReaderFont.ORIGINAL.name -> null
    ReaderFont.SERIF.name -> FontFamily.SERIF
    ReaderFont.SANS_SERIF.name -> FontFamily.SANS_SERIF
    ReaderFont.OPEN_DYSLEXIC.name -> FontFamily.OPEN_DYSLEXIC
    ReaderFont.ACCESSIBLE_DFA.name -> FontFamily.ACCESSIBLE_DFA
    ReaderFont.IA_WRITER_DUOSPACE.name -> FontFamily.IA_WRITER_DUOSPACE
    // Newsreader y las importadas, declaradas en ReaderFragment con su identificador.
    else -> FontFamily(font)
}
