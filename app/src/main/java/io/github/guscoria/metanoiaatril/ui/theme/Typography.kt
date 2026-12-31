package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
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
    fun TextStyle.text() = (if (family == null) this else copy(fontFamily = family)).scaled(scale)
    fun TextStyle.title() = copy(fontFamily = family ?: Newsreader, fontWeight = FontWeight.Medium).scaled(scale)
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

private fun TextStyle.scaled(by: Float) = copy(fontSize = fontSize * by, lineHeight = lineHeight * by, letterSpacing = letterSpacing * by)

/** Lo que ocupa a lo ancho la más larga de [words], en una línea. */
@Composable
internal fun TextStyle.widthOf(words: List<String>): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(this, words, density) { with(density) { measurer.widest(words, this@widthOf).toDp() } }
}

/**
 * La misma letra o, si alguna de [words] no cabe en [room], encogida lo justo para la más larga: las palabras de una
 * misma fila van siempre del mismo tamaño (docs/08, M-42).
 */
@Composable
internal fun TextStyle.fitting(words: List<String>, room: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(this, words, room, density) {
        val width = with(density) { room.toPx() }
        val widest = measurer.widest(words, this)
        if (widest <= width) return@remember this
        // El ancho no baja en proporción exacta al tamaño: se comprueba y se sigue.
        generateSequence(width / widest) { it * 0.98f }.map { scaled(it.coerceAtLeast(SMALLEST)) }
            .first { it.fontSize <= fontSize * SMALLEST || measurer.widest(words, it) <= width }
    }
}

private const val SMALLEST = 0.2f

private fun TextMeasurer.widest(words: List<String>, style: TextStyle) = words.maxOf { measure(it, style, softWrap = false, maxLines = 1).size.width }

/** Para caber ha quedado más pequeña que la letra normal: mejor colocar las palabras de otra forma (docs/08, M-42). */
@Composable
internal fun TextStyle.tooSmallFor(asked: TextStyle): Boolean =
    fontSize < asked.fontSize && with(LocalDensity.current) { fontSize.toDp() < Typography().labelLarge.fontSize.value.dp }

/** Para una etiqueta suelta con poco sitio: se encoge, sin cortarse. Las de una fila, con [fitting]. */
internal fun TextStyle.shrinkToFit(min: TextUnit = 6.sp) = TextAutoSize.StepBased(minFontSize = min, maxFontSize = fontSize)
