package io.github.guscoria.metanoiaatril.ui.reader

import io.github.guscoria.metanoiaatril.data.settings.ColumnMode
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.readium.r2.navigator.preferences.Color
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi

/** Instrumentada: Readium usa android.graphics.Color al cargar sus tipos de preferencias. */
@OptIn(ExperimentalReadiumApi::class)
@RunWith(AndroidJUnit4::class)
class ReaderPreferencesTest {

    @Test
    fun predeterminadosRespetanElLibroYJustifican() {
        val p = ReaderSettings().toEpubPreferences()
        assertEquals(true, p.publisherStyles)
        assertEquals(TextAlign.JUSTIFY, p.textAlign)
        assertNull(p.fontFamily)
        assertEquals(false, p.scroll)
        assertEquals(ColumnCount.AUTO, p.columnCount)
    }

    @Test
    fun cadaTemaFijaSusColoresYBase() {
        ReaderTheme.entries.forEach { theme ->
            val p = ReaderSettings(theme = theme).toEpubPreferences()
            assertEquals(Color(theme.palette.background), p.backgroundColor)
            assertEquals(Color(theme.palette.text), p.textColor)
            assertEquals(if (theme.palette.isDark) Theme.DARK else Theme.LIGHT, p.theme)
        }
    }

    @Test
    fun temasOscurosTienenTextoMasClaroQueElFondo() {
        fun luminance(argb: Int) = ((argb shr 16) and 0xFF) * 299 + ((argb shr 8) and 0xFF) * 587 + (argb and 0xFF) * 114
        ReaderTheme.entries.forEach { theme ->
            val palette = theme.palette
            assertEquals(theme.name, palette.isDark, luminance(palette.text) > luminance(palette.background))
        }
    }

    @Test
    fun traduceAlineacionColumnasModoYFuente() {
        val p = ReaderSettings(justify = false, columns = ColumnMode.TWO, scroll = true, font = ReaderFont.OPEN_DYSLEXIC.name)
            .toEpubPreferences()
        assertEquals(TextAlign.START, p.textAlign)
        assertEquals(ColumnCount.TWO, p.columnCount)
        assertEquals(true, p.scroll)
        assertEquals(FontFamily.OPEN_DYSLEXIC, p.fontFamily)
    }

    @Test
    fun conservaElMargenInternoDeReadium() {
        assertTrue((ReaderSettings().toEpubPreferences().pageMargins ?: 0.0) > 0.0)
    }
}
