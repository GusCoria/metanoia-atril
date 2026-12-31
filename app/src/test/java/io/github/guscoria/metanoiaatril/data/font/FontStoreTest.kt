package io.github.guscoria.metanoiaatril.data.font

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FontStoreTest {
    @Test
    fun `reconoce TTF y OTF por su contenido`() {
        assertEquals("ttf", fontExtension(byteArrayOf(0, 1, 0, 0)))
        assertEquals("otf", fontExtension("OTTO".toByteArray()))
        assertNull(fontExtension("ttcf".toByteArray()))
        assertNull(fontExtension("wOFF".toByteArray()))
        assertNull(fontExtension("%PDF".toByteArray()))
    }

    @Test
    fun `el nombre del archivo no puede salir de su carpeta ni romper la direccion`() {
        assertEquals("EBGaramond-Regular.ttf", fontFileName("EBGaramond-Regular.ttf", "ttf"))
        assertEquals("a-b.otf", fontFileName("../a = b.ttf", "otf"))
        assertEquals("letra.ttf", fontFileName("明朝.ttf", "ttf"))
        assertEquals("letra.ttf", fontFileName(null, "ttf"))
    }

    @Test
    fun `quitar los colores solo cambia el nombre de esas dos tablas`() {
        fun font(vararg tags: String) = "OTTO\u0000${tags.size.toChar()}......".toByteArray() + tags.flatMap { "${it}CPAL........".toByteArray().toList() }
        assertEquals(
            font("CFF ", "COLr", "CPAl", "cmap").decodeToString(),
            font("CFF ", "COLR", "CPAL", "cmap").withoutColors().decodeToString(),
        )
    }
}
