package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import io.github.guscoria.metanoiaatril.data.dictionary.EntryPart
import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryEntryLinesTest {
    private fun lines(text: String, type: Char = 'h') = entryLines(listOf(EntryPart(type, text)))

    private fun List<EntryLine>.texts() = map { listOfNotNull(it.marker?.ifEmpty { "-" }, it.text.text).joinToString(" ") }

    @Test
    fun `reader dict, como en la maqueta`() {
        val entry = lines(
            "[ˈkasa]\n<p><b>Sustantivo</b> <i>f.</i></p><ol><li>Vivienda.</li><li>Domicilio.</li>" +
                "<ol style=\"list-style-type:lower-alpha\"><li><b>Uso:</b> sin artículo.</li><li>En particular, el propio.</li><li><b>Sinónimos:</b> hogar, lar.</li></ol>" +
                "<li>Linaje.</li></ol><p><b>Verbo</b></p><ol><li>Forma de <i>casar</i>.</li></ol>",
        )
        assertEquals(
            listOf("[ˈkasa]", "Sustantivo f.", "1. Vivienda.", "2. Domicilio.", "- Uso: sin artículo.", "a. En particular, el propio.", "- Sinónimos: hogar, lar.", "3. Linaje.", "Verbo", "1. Forma de casar."),
            entry.texts(),
        )
        val (sound, category, sense, note) = LineKind.entries
        assertEquals(listOf(sound, category, sense, sense, note, sense, note, sense, category, sense), entry.map { it.kind })
        assertEquals(listOf(0, 0, 1, 1, 1, 2, 1, 1, 0, 1), entry.map { it.level })
    }

    @Test
    fun `un numero elevado no se junta con el anterior`() {
        val line = lines("<p><b>Noun</b></p><ol><li>Un millón, 10<sup>6</sup>.</li></ol>").last().text
        assertEquals("Un millón, 106.", line.text)
        assertEquals(BaselineShift.Superscript to "6", line.spanStyles.single().let { it.item.baselineShift to line.text.substring(it.start, it.end) })
    }

    @Test
    fun `con otra forma se ensena tal como viene, sin perder nada`() {
        val entry = lines("<div><div><font class=\"grammar\">noun</font></div><p>Un <b>animal</b>, <i>doméstico</i></p><ul><li>can<br>perro</li><li>chucho<ol><li>a</li></ol></li></ul></div>")
        assertEquals(listOf("noun", "Un animal, doméstico", "• can", "- perro", "• chucho", "1. a"), entry.texts())
        assertEquals(listOf(0, 0, 1, 1, 1, 2), entry.map { it.level })
        assertEquals(listOf(FontWeight.Bold to "animal", null to "doméstico"), entry[1].text.run { spanStyles.map { it.item.fontWeight to text.substring(it.start, it.end) } })
        assertEquals(FontStyle.Italic, entry[1].text.spanStyles[1].item.fontStyle)
    }

    @Test
    fun `solo texto, sin codigo, imagenes ni enlaces`() {
        assertEquals(listOf("ver perro & gato"), lines("<script>alert(1)</script><img src=x><a href=\"http://x\">ver perro</a> &amp; gato").texts())
        assertEquals(listOf("uno", "dos"), lines("uno\n\n  dos ", 'm').texts())
        assertEquals(listOf("def", "ejemplo"), lines("<k>perro</k>\ndef\n<ex>ejemplo</ex>", 'x').texts())
        assertEquals(LineKind.PRONUNCIATION, lines("pip", 't').single().kind)
        assertEquals(emptyList<EntryLine>(), lines("res:foto.jpg", 'r'))
        assertEquals(emptyList<EntryLine>(), lines("", 'h'))
        assertEquals(listOf("x"), lines("<div>".repeat(50_000) + "x").texts())
    }
}
