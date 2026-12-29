package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import io.github.guscoria.metanoiaatril.ui.reader.rememberFontFamily

/** Letra de los títulos (docs/08). Fuente variable incluida en la app; licencia OFL en assets/licenses. */
val Newsreader = FontFamily(newsreader(FontWeight.Medium, opticalSize = 24f))

/** Newsreader para toda la app: con los grosores que los títulos no usan. */
private val NewsreaderEverywhere = FontFamily(
    newsreader(FontWeight.Normal, opticalSize = 16f),
    newsreader(FontWeight.Medium, opticalSize = 24f),
    newsreader(FontWeight.Bold, opticalSize = 16f),
)

private fun newsreader(weight: FontWeight, opticalSize: Float) = Font(
    R.font.newsreader,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.Setting("opsz", opticalSize)),
)

/** Letra elegida para toda la app (docs/08, M-25); null en «De Atril», que combina dos. */
@Composable
internal fun appFontFamily(font: ReaderFont): FontFamily? = when (font) {
    ReaderFont.ORIGINAL -> null
    ReaderFont.NEWSREADER -> NewsreaderEverywhere
    else -> rememberFontFamily(font.name)
}

/** Con [family] null, «De Atril»: Newsreader en los títulos y la del sistema en lo demás. [scale]: el tamaño elegido. */
internal fun atrilTypography(family: FontFamily?, scale: Float = 1f): Typography = Typography().run {
    fun TextStyle.scaled() = copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale, letterSpacing = letterSpacing * scale)
    fun TextStyle.text() = (if (family == null) this else copy(fontFamily = family)).scaled()
    fun TextStyle.title() = copy(fontFamily = family ?: Newsreader, fontWeight = FontWeight.Medium).scaled()
    copy(
        displayLarge = displayLarge.text(),
        displayMedium = displayMedium.text(),
        displaySmall = displaySmall.text(),
        headlineLarge = headlineLarge.text(),
        headlineMedium = headlineMedium.title(),
        headlineSmall = headlineSmall.title(),
        titleLarge = titleLarge.title(),
        titleMedium = titleMedium.title(),
        // No es de título: Material la usa en las pestañas y los ajustes en sus etiquetas.
        titleSmall = titleSmall.text(),
        bodyLarge = bodyLarge.text(),
        bodyMedium = bodyMedium.text(),
        bodySmall = bodySmall.text(),
        labelLarge = labelLarge.text(),
        labelMedium = labelMedium.text(),
        labelSmall = labelSmall.text(),
    )
}

/** Cuánto ha crecido la letra: el tamaño de Android por el de la app. */
@Composable
internal fun textScale(): Float = LocalDensity.current.fontScale * (MaterialTheme.typography.bodyLarge.fontSize.value / Typography().bodyLarge.fontSize.value)

/** Para etiquetas de una línea con poco sitio: se encogen, sin cortarse, con una letra ancha o la del sistema grande. */
internal fun TextStyle.shrinkToFit(min: TextUnit = 6.sp) = TextAutoSize.StepBased(minFontSize = min, maxFontSize = fontSize)
