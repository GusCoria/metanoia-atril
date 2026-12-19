package io.github.guscoria.metanoiaatril.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PageFitTest {
    @Test
    fun `se inserta al final de la cabecera y conserva los acentos`() {
        val html = "<html><head><title>Año</title></HEAD><body>¿Qué? — «sí»</body></html>"
        val result = insertPageFit(html.toByteArray()).toString(Charsets.UTF_8)
        assertTrue(result.startsWith("<html><head><title>Año</title><script"))
        assertTrue(result.endsWith("</script></HEAD><body>¿Qué? — «sí»</body></html>"))
    }

    @Test
    fun `lo insertado es ASCII`() {
        val result = insertPageFit("</head>".toByteArray())
        assertEquals(emptyList<Byte>(), result.filter { it < 0 || it == '?'.code.toByte() })
    }

    @Test
    fun `insertarlo dos veces es como una`() {
        val once = insertPageFit("<head></head>".toByteArray())
        assertSame(once, insertPageFit(once))
    }

    @Test
    fun `Readium no lo confunde con estilos del libro`() {
        val result = insertPageFit("</head>".toByteArray()).toString(Charsets.UTF_8)
        listOf("<link ", " style=", "<style").forEach { assertEquals(false, it in result) }
    }

    @Test
    fun `sin cabecera no cambia nada`() {
        val html = "<p>hola</p>".toByteArray()
        assertSame(html, insertPageFit(html))
    }
}
