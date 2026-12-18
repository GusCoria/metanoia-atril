package io.github.guscoria.metanoiaatril.data.note

import io.github.guscoria.metanoiaatril.data.note.BlockType.BULLET
import io.github.guscoria.metanoiaatril.data.note.BlockType.NUMBERED
import io.github.guscoria.metanoiaatril.data.note.BlockType.PARAGRAPH
import io.github.guscoria.metanoiaatril.data.note.BlockType.QUOTE
import io.github.guscoria.metanoiaatril.data.note.InlineStyle.BOLD
import io.github.guscoria.metanoiaatril.data.note.InlineStyle.ITALIC
import io.github.guscoria.metanoiaatril.data.note.InlineStyle.UNDERLINE
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteMarkdownTest {
    private val note = listOf(
        TextBlock(PARAGRAPH, listOf(TextRun("Releer "), TextRun("despacio", setOf(BOLD)), TextRun(" y "), TextRun("con calma", setOf(BOLD, ITALIC)))),
        TextBlock(BULLET, listOf(TextRun("Niebla"))),
        TextBlock(BULLET, listOf(TextRun("San Manuel ", setOf(UNDERLINE)), TextRun("Bueno", setOf(ITALIC, UNDERLINE)))),
        TextBlock(NUMBERED, listOf(TextRun("Primero"))),
        TextBlock(NUMBERED, listOf(TextRun("Segundo"))),
        TextBlock(QUOTE, listOf(TextRun("Lo que no se dice, se pierde."))),
        TextBlock(PARAGRAPH, listOf(TextRun("- 3. *raro* <u> \\ # _ fin"))),
    )

    @Test
    fun `escribe los seis formatos en Markdown`() {
        assertEquals(
            """
            Releer **despacio** y ***con calma***

            - Niebla
            - <u>San Manuel *Bueno*</u>

            1. Primero
            2. Segundo

            > Lo que no se dice, se pierde.

            \- 3. \*raro\* \<u\> \\ \# \_ fin
            """.trimIndent(),
            NoteMarkdown.write(note),
        )
    }

    @Test
    fun `los espacios del borde quedan fuera de las marcas`() {
        val runs = listOf(TextRun("hola ", setOf(BOLD)), TextRun("mundo"), TextRun(" y ", setOf(ITALIC)), TextRun("fin", setOf(ITALIC)))
        assertEquals("**hola** mundo *y fin*", NoteMarkdown.write(listOf(TextBlock(PARAGRAPH, runs))))
    }

    @Test
    fun `lo escrito se lee igual`() {
        assertEquals(note, NoteMarkdown.read(NoteMarkdown.write(note)))
    }

    @Test
    fun `un parrafo que empieza como lista no se convierte en lista`() {
        val text = listOf(TextBlock(PARAGRAPH, listOf(TextRun("3. de enero"))))
        assertEquals(text, NoteMarkdown.read(NoteMarkdown.write(text)))
    }

    @Test
    fun `los parrafos vacios se omiten y el texto plano no lleva marcas`() {
        val text = listOf(TextBlock(PARAGRAPH, emptyList()), TextBlock(PARAGRAPH, listOf(TextRun("hola", setOf(BOLD)))))
        assertEquals("**hola**", NoteMarkdown.write(text))
        assertEquals("Niebla\nPrimero", NoteMarkdown.plainText("- **Niebla**\n1. Primero"))
    }
}
