package io.github.guscoria.metanoiaatril.data.book

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Tamaño de una portada reducida para caber en [maxWidth] x [maxHeight] conservando la proporción.
 * Nunca amplía. Devuelve el tamaño original si ya cabe.
 */
internal fun fitWithin(width: Int, height: Int, maxWidth: Int, maxHeight: Int): Pair<Int, Int> {
    require(width > 0 && height > 0) { "Dimensiones inválidas: ${width}x$height" }
    val scale = minOf(maxWidth.toDouble() / width, maxHeight.toDouble() / height, 1.0)
    return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
}
