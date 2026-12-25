package io.github.guscoria.metanoiaatril.ui.notes

import io.github.guscoria.metanoiaatril.data.searchWords
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.NoteEntity
import io.github.guscoria.metanoiaatril.data.db.NoteTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteOrganizerTest {
    private fun book(hash: String, title: String) =
        BookEntity(contentHash = hash, title = title, authors = null, language = null, publisher = null, coverPath = null,
            storageLocation = StorageLocation.PRIVATE, fileUri = "", addedAt = 0)

    private fun card(id: String, book: BookEntity? = null, hash: String? = book?.contentHash, chapter: String? = null, page: Int? = null, created: Long = 0) =
        NoteCard(
            NoteEntity(id, hash, book?.title ?: hash, null, chapter, null, null, page, title = id, createdAt = created, modifiedAt = created,
                linkedBookHash = hash, linkedBookTitle = book?.title ?: hash, linkedChapter = chapter),
            book,
        )

    @Test
    fun `busca sin mayusculas ni acentos, en todos los campos y con todas las palabras`() {
        val note = card("Crítica", book("a", "El idiota")).copy(tags = listOf(NoteTag("Crítica", 1, "Rusia")))
        assertTrue(note.matches(searchWords("  CRITICA ")))
        assertTrue(note.matches(searchWords("idiota rusia")))
        assertFalse(note.matches(searchWords("idiota francia")))
        assertTrue(note.matches(searchWords("")))
    }

    @Test
    fun `agrupa por libro y capitulo, con los no disponibles y sin libro al final`() {
        val b = book("b", "Bóvedas")
        val a = book("a", "Ábaco")
        val sections = groupByBook(
            listOf(
                card("libre"),
                card("perdida", hash = "x"),
                card("pendiente", hash = "a").copy(notRecovered = true),
                card("b2", b, chapter = "II", page = 20),
                card("b1", b, chapter = "I", page = 5),
                card("b1bis", b, chapter = "I", page = 3),
                card("a1", a, chapter = "I", page = 1),
            ),
        )
        assertEquals(listOf("Ábaco", "Bóvedas"), sections.filterIsInstance<NoteSection.Book>().map { it.book.title })
        val bovedas = sections[1].chapters
        assertEquals(listOf("I", "II"), bovedas.map { it.chapter })
        assertEquals(listOf("b1bis", "b1"), bovedas[0].cards.map { it.note.id })
        assertEquals(listOf("pendiente"), (sections[2] as NoteSection.NotRecovered).chapters.single().cards.map { it.note.id })
        assertTrue(sections[3] is NoteSection.Unavailable)
        assertTrue(sections[4] is NoteSection.NoBook)
        assertEquals(7, sections.sumOf { s -> s.chapters.sumOf { it.cards.size } })
    }
}
