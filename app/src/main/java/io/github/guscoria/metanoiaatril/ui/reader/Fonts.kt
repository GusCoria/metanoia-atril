package io.github.guscoria.metanoiaatril.ui.reader

import android.content.Context
import android.graphics.Typeface
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.font.ACCESSIBLE_DFA_PATH
import io.github.guscoria.metanoiaatril.data.font.accessibleDfa
import io.github.guscoria.metanoiaatril.data.font.fontsDir
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.ui.theme.Newsreader
import java.io.File
import java.io.IOException

/** Las que el lector ofrece, además de «Del libro»: las sugeridas en su orden y después las importadas, por nombre. */
internal fun ReaderSettings.offeredFonts(): List<String> =
    (SUGGESTED_FONTS + importedFonts.entries.sortedBy { it.value.lowercase() }.map { it.key }).filter { it in pinnedFonts }

internal val SUGGESTED_FONTS = (ReaderFont.entries - ReaderFont.ORIGINAL).map { it.name }

@Composable
internal fun fontName(id: String, settings: ReaderSettings): String =
    settings.importedFonts[id] ?: ReaderFont.entries.firstOrNull { it.name == id }?.let { stringResource(it.label) } ?: id

/** La letra con la que se escribe su propio nombre. */
@Composable
internal fun rememberFontFamily(id: String): FontFamily {
    val context = LocalContext.current
    return remember(id) {
        when (id) {
            ReaderFont.ORIGINAL.name, ReaderFont.SANS_SERIF.name -> FontFamily.SansSerif
            ReaderFont.SERIF.name -> FontFamily.Serif
            ReaderFont.NEWSREADER.name -> Newsreader
            // Las que Readium trae para las páginas del libro.
            ReaderFont.OPEN_DYSLEXIC.name -> assetFont(context, "readium/fonts/OpenDyslexic-Regular.otf")
            ReaderFont.ACCESSIBLE_DFA.name -> plainDfaFont(context)
            ReaderFont.IA_WRITER_DUOSPACE.name -> assetFont(context, "readium/readium-css/fonts/iAWriterDuospace-Regular.ttf")
            else -> fileFont(File(fontsDir(context), id))
        }
    }
}

/** Solo traen el grosor normal: declaradas así, Android imita la negrita y la cursiva que pida la app (docs/08, M-25). */
private fun assetFont(context: Context, path: String) =
    if (Typeface.Builder(context.assets, path).build() == null) FontFamily.Default else FontFamily(Font(path, context.assets))

/** Sin sus colores, en un archivo que Android borra al actualizar la app. Si no se puede escribir, la original. */
private fun plainDfaFont(context: Context): FontFamily {
    val file = File(context.codeCacheDir, "accessible-dfa.otf")
    return try {
        if (!file.exists()) {
            val draft = File(context.codeCacheDir, "${file.name}.tmp")
            draft.writeBytes(accessibleDfa(context))
            draft.renameTo(file)
        }
        FontFamily(Font(file))
    } catch (e: IOException) {
        Log.w("Fonts", "No se pudo preparar AccessibleDfA", e)
        assetFont(context, ACCESSIBLE_DFA_PATH)
    }
}

internal fun fileFont(file: File) = Typeface.Builder(file).build().family()

/** Un archivo que ya no se puede leer no debe cerrar la app: se enseña con la del sistema. */
private fun Typeface?.family() = if (this == null) FontFamily.Default else FontFamily(this)

private val ReaderFont.label: Int
    get() = when (this) {
        ReaderFont.ORIGINAL -> R.string.font_original
        ReaderFont.SERIF -> R.string.font_serif
        ReaderFont.SANS_SERIF -> R.string.font_sans_serif
        ReaderFont.OPEN_DYSLEXIC -> R.string.font_open_dyslexic
        ReaderFont.ACCESSIBLE_DFA -> R.string.font_accessible_dfa
        ReaderFont.IA_WRITER_DUOSPACE -> R.string.font_ia_writer
        ReaderFont.NEWSREADER -> R.string.font_newsreader
    }
