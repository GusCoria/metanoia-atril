package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.ui.geometry.Offset

/**
 * Qué parte de una imagen de [width] × [height] píxeles queda en el marco de la portada, con forma 2:3.
 * Con [zoom] 1 el marco abarca todo lo que cabe; el centro va en píxeles de la imagen. Siempre queda dentro de ella.
 */
internal data class CoverFrame(
    val width: Int,
    val height: Int,
    val zoom: Float = 1f,
    val centerX: Float = width / 2f,
    val centerY: Float = height / 2f,
) {
    private val fullWidth = minOf(width.toFloat(), height * 2f / 3f)

    /** Hasta que el recorte mida [MIN_WIDTH] píxeles de ancho: más cerca, la portada se vería borrosa. */
    val maxZoom = maxOf(1f, fullWidth / MIN_WIDTH)
    val cropWidth get() = fullWidth / zoom
    val cropHeight get() = cropWidth * 3f / 2f
    val left get() = centerX - cropWidth / 2f
    val top get() = centerY - cropHeight / 2f

    /**
     * Sigue a los dedos sobre un marco de [frameWidth] píxeles de pantalla: [focus] es el punto entre los dedos, medido
     * desde el centro del marco, y [pan], cuánto se movieron. El punto de la imagen bajo los dedos queda bajo ellos.
     */
    fun moved(frameWidth: Float, focus: Offset, pan: Offset, zoomChange: Float): CoverFrame {
        val scale = frameWidth / cropWidth
        val pointX = centerX + focus.x / scale
        val pointY = centerY + focus.y / scale
        val newZoom = (zoom * zoomChange).coerceIn(1f, maxZoom)
        val newScale = frameWidth / (fullWidth / newZoom)
        return copy(
            zoom = newZoom,
            centerX = pointX - (focus.x + pan.x) / newScale,
            centerY = pointY - (focus.y + pan.y) / newScale,
        ).inside()
    }

    /** Lleva el marco dentro de la imagen. */
    fun inside(): CoverFrame = copy(
        centerX = centerX.coerceIn(cropWidth / 2f, width - cropWidth / 2f),
        centerY = centerY.coerceIn(cropHeight / 2f, height - cropHeight / 2f),
    )

    private companion object {
        const val MIN_WIDTH = 200f
    }
}
