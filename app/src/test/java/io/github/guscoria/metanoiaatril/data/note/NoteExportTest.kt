package io.github.guscoria.metanoiaatril.data.note

import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteExportTest {
    private val zone = ZoneOffset.UTC
    private fun at(text: String) = LocalDateTime.parse(text).toInstant(zone).toEpochMilli()

    private val fromBook = NoteEntity(
        id = "1", bookHash = "h", bookTitle = "Cien años de soledad", bookAuthors = "Gabriel García Márquez",
        chapter = "I", quote = "El secreto de una buena vejez.", locatorJson = null, page = 12,
        title = "El secreto de una buena vejez", content = "Mi texto, con **negrita**.",
        createdAt = at("2026-12-17T10:30"), modifiedAt = at("2026-12-18T09:12"),
        linkedBookHash = "h", linkedBookTitle = "Cien años de soledad", linkedBookAuthors = "Gabriel García Márquez",
        linkedChapter = "I",
    )

    // Sin libro, sin título y sin editar después: no lleva datos vacíos ni "Modificada".
    private val free = NoteEntity(
        "2", null, null, null, null, null, null, null, title = "", content = "Ideas sobre la soledad",
        createdAt = at("2026-12-17T11:00"), modifiedAt = at("2026-12-17T11:00"),
    )

    @Test
    fun unaNotaEmpiezaPorSuTituloSinIndice() {
        assertEquals(
            """
            # El secreto de una buena vejez

            > El secreto de una buena vejez.

            Mi texto, con **negrita**.

            * Libro: Cien años de soledad
            * Autor: Gabriel García Márquez
            * Capítulo: I
            * Página: 12
            * Etiquetas: soledad, vejez
            * Creada: 2026-12-17 10:30
            * Modificada: 2026-12-18 09:12
            """.trimIndent(),
            NoteExport.markdown(listOf(ExportedNote(fromBook, listOf("soledad", "vejez"))), zone),
        )
        assertEquals("El secreto de una buena vejez.md", NoteExport.fileName(listOf(ExportedNote(fromBook, emptyList()))))
    }

    @Test
    fun variasLlevanIndiceYEncabezadosEnSuOrden() {
        val moved = fromBook.copy(linkedBookHash = null, linkedBookTitle = null, linkedBookAuthors = null, linkedChapter = null)
        val notes = listOf(ExportedNote(free, emptyList()), ExportedNote(moved, emptyList()))
        assertEquals(
            """
            - [Ideas sobre la soledad](#ideas-sobre-la-soledad)
            - [El secreto de una buena vejez](#el-secreto-de-una-buena-vejez)

            ## Ideas sobre la soledad

            Ideas sobre la soledad

            * Creada: 2026-12-17 11:00

            ## El secreto de una buena vejez

            > El secreto de una buena vejez.

            Mi texto, con **negrita**.

            * Original: Cien años de soledad · I
            * Creada: 2026-12-17 10:30
            * Modificada: 2026-12-18 09:12
            """.trimIndent(),
            NoteExport.markdown(notes, zone),
        )
        assertEquals("notas.md", NoteExport.fileName(notes))
    }

    @Test
    fun anclasComoLasDeLosEditores() {
        assertEquals(
            listOf("qué-es-la-vida", "qué-es-la-vida-1", "qué-es-la-vida-2"),
            NoteExport.anchors(listOf("¿Qué es la vida?", "Qué es la vida", "Qué es la vida")),
        )
    }
}
