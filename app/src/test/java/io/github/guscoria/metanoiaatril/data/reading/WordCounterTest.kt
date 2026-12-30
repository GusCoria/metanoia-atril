package io.github.guscoria.metanoiaatril.data.reading

import org.junit.Assert.assertEquals
import org.junit.Test

class WordCounterTest {
    @Test
    fun `cuenta palabras, no etiquetas ni signos`() {
        assertEquals(9, count("<p>En un lugar&#160;de la <b>Man</b>cha, de cuyo nombre…</p>"))
        assertEquals("Los párrafos pegados no juntan palabras", 4, count("<p>Uno dos</p><p>tres</p><h2>IV</h2>"))
        assertEquals("Los guiones y las rayas separan", 3, count("<p>—¿Qué? —dijo—. ¡Ah!</p>"))
        assertEquals("La letra capital es parte de su palabra", 2, count("<p><span>E</span>n caf&#233;</p>"))
        assertEquals(0, count("<img src=\"a.jpg\" alt=\"Una portada\"/>"))
    }

    @Test
    fun `una etiqueta vacia de la cabecera no se traga el capitulo`() {
        assertEquals(2, countWords(page("<title/><style>p { color: red }</style><script src=\"a.js\"/>", "<p>Hola mundo</p>")))
    }

    @Test
    fun `respeta la codificacion del libro`() {
        val html = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><html xmlns=\"http://www.w3.org/1999/xhtml\"><body><p>corazón ñandú</p></body></html>"
        assertEquals(2, countWords(html.toByteArray(Charsets.ISO_8859_1)))
    }

    private fun count(body: String) = countWords(page("<title>No cuenta</title>", body))

    private fun page(head: String, body: String) =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?><html xmlns=\"http://www.w3.org/1999/xhtml\"><head>$head</head><body>$body</body></html>".toByteArray()
}
