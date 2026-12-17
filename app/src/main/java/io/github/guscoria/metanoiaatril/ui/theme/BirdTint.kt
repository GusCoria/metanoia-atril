package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Pinta un ave (en escala de grises) con los colores del tema (docs/diseno/DISENO.md, "Color de las aves"). */
internal fun ColorScheme.birdTint(): ColorMatrix =
    if (background.luminance() < 0.5f) {
        duotone(dark = lerp(background, primary, 0.62f), light = lerp(primary, onBackground, 0.9f))
    } else {
        duotone(dark = lerp(onBackground, primary, 0.7f), light = lerp(background, primary, 0.1f))
    }

/** El negro pasa a [dark], el blanco a [light] y los grises quedan entre ambos según su luminosidad. */
internal fun duotone(dark: Color, light: Color): ColorMatrix {
    fun row(from: Float, to: Float): FloatArray {
        val range = to - from
        return floatArrayOf(range * 0.2126f, range * 0.7152f, range * 0.0722f, 0f, from * 255f)
    }
    return ColorMatrix(
        row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) +
            floatArrayOf(0f, 0f, 0f, 1f, 0f),
    )
}
