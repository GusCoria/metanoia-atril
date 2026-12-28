package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import io.github.guscoria.metanoiaatril.data.dictionary.EntryPart
import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryEntryLinesTest {
    private fun lines(text: String, type: Char = 'h') = entryLines(listOf(EntryPart(type, text)))

    private fun List<EntryLine>.texts() = map { listOfNotNull(it.marker?.ifEmpty { "-" }, it.text.text).joinToString(" ") }

    @Test
    fun `WikDict, la traduccion y debajo su aclaracion`() {
        val entry = lines(
            "<div>/<font color=\"gray\">haws</font>/, /<font color=\"gray\">haʊ̯s</font>/<br>\n" +
                "<div><font class=\"grammar\" color=\"green\">noun</font></div><ol>" +
                "<li><ol><li>dynasty</li><li>an establishment</li></ol><div>casa</div></li>" +
                "<li>human abode<ol><li><div>casa</div></li><li><div>casalicio</div></li></ol></li>" +
                "<li><div>cámara</div></li></ol></div>",
        )
        assertEquals(listOf("/haws/, /haʊ̯s/", "noun", "1. casa", "- dynasty; an establishment", "2. casa, casalicio", "- human abode", "3. cámara"), entry.texts())
        assertEquals(listOf(LineKind.PRONUNCIATION, LineKind.CATEGORY, LineKind.SENSE, LineKind.NOTE), entry.map { it.kind }.take(4))
    }

    @Test
    fun `WikDict con un solo sentido no lleva numero`() {
        val grammar = "<div><div><font class=\"grammar\">adverb</font></div>"
        assertEquals(listOf("adverb", "nevertheless, though"), lines("$grammar<ol><li><div>nevertheless</div></li><li><div>though</div></li></ol></div>").texts())
        assertEquals(listOf("adverb", "pío", "quiet sound"), lines("${grammar}quiet sound<div>pío</div></div>").texts())
        assertEquals(listOf("adverb", "1. uno", "2. dos"), lines("$grammar<ol><li>uno</li><li>dos</li></ol></div>").texts())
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
