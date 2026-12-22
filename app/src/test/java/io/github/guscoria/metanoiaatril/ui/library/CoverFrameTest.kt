package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverFrameTest {
    private val photo = CoverFrame(1200, 900)

    @Test
    fun sinMoverNadaQuedaElRecorteCentrado() {
        assertEquals(listOf(600f, 900f, 300f, 0f), listOf(photo.cropWidth, photo.cropHeight, photo.left, photo.top))
        val tall = CoverFrame(600, 1200)
        assertEquals(listOf(600f, 900f, 0f, 150f), listOf(tall.cropWidth, tall.cropHeight, tall.left, tall.top))
    }

    @Test
    fun noSeSaleDeLaImagen() {
        // El marco mide 300 px en pantalla: 1 px de pantalla son 2 de la imagen.
        val right = photo.moved(300f, Offset.Zero, pan = Offset(-1000f, 0f), zoomChange = 1f)
        assertEquals(600f, right.left)
        val left = photo.moved(300f, Offset.Zero, pan = Offset(1000f, -50f), zoomChange = 1f)
        assertEquals(listOf(0f, 0f), listOf(left.left, left.top))
        val part = photo.moved(300f, Offset.Zero, pan = Offset(50f, 0f), zoomChange = 1f)
        assertEquals(200f, part.left)
    }

    @Test
    fun ampliaSinPasarDelLimiteYConservaElPuntoBajoLosDedos() {
        assertEquals(1f, photo.moved(300f, Offset.Zero, Offset.Zero, zoomChange = 0.5f).zoom)
        assertEquals(3f, photo.moved(300f, Offset.Zero, Offset.Zero, zoomChange = 10f).zoom)

        // Dedos 60 px a la derecha del centro del marco: el punto x = 720 de la imagen sigue debajo al ampliar al doble.
        val closer = photo.moved(300f, focus = Offset(60f, 0f), pan = Offset.Zero, zoomChange = 2f)
        assertEquals(2f, closer.zoom)
        assertEquals(720f, closer.centerX + 60f * closer.cropWidth / 300f, 0.01f)
        assertEquals(listOf(300f, 450f), listOf(closer.cropWidth, closer.cropHeight))
    }

    @Test
    fun unaImagenPequenaNoSeAmplia() {
        assertEquals(1f, CoverFrame(150, 300).moved(100f, Offset.Zero, Offset.Zero, zoomChange = 4f).zoom)
    }
}
