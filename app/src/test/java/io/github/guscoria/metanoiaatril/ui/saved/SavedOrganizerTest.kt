package io.github.guscoria.metanoiaatril.ui.saved

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedOrganizerTest {

    private fun book(hash: String, title: String, authors: String? = null) =
        BookEntity(contentHash = hash, title = title, authors = authors, language = null, publisher = null, coverPath = null, storageLocation = StorageLocation.PRIVATE, fileUri = "file:///$hash", addedAt = 0)

    private val quijote = book("q", "Don Quijote", "Miguel de Cervantes")
    private val regenta = book("r", "La Regenta")
    private val today = LocalDate.of(2026, 12, 29)
    private fun at(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun page(id: String, book: BookEntity, title: String = "", date: LocalDate = today, chapter: String? = null, page: Int? = null, progression: Double? = null, description: String = "") =
        SavedCard.Page(BookmarkEntity(id, book.contentHash, "{}", "En esto descubrieron treinta molinos", chapter, page, at(date), 0, title, description), book, progression)

    private fun passage(id: String, book: BookEntity, color: Int = HIGHLIGHT_COLORS[0], text: String = "rocín flaco", date: LocalDate = today) =
        SavedCard.Passage(HighlightEntity(id, book.contentHash, "{}", text, color, null, null, at(date), 0), book)

    private fun List<SavedCard>.ids(filters: SavedFilters) = filtered(filters, today, ZoneOffset.UTC).cards.map { it.id }

    @Test
    fun `cada tipo aparte, los mas recientes primero`() {
        val cards = listOf(page("vieja", quijote, date = today.minusDays(2)), passage("res", quijote), page("nueva", regenta))
        assertEquals(listOf("nueva", "vieja"), cards.ids(SavedFilters()))
        assertEquals(listOf("res"), cards.ids(SavedFilters(SavedKind.HIGHLIGHTS)))
    }

    @Test
    fun `busca en el libro, el autor, el texto, el titulo y la descripcion`() {
        val cards = listOf(page("a", quijote, title = "La quema", description = "Para leer en voz alta"), page("b", regenta))
        assertEquals(listOf("a"), cards.ids(SavedFilters(query = "cervántes QUEMA voz")))
        assertEquals(listOf("a", "b"), cards.ids(SavedFilters(query = "molinos")))
        assertEquals(emptyList<String>(), cards.ids(SavedFilters(query = "quema regenta")))
    }

    @Test
    fun `los filtros se combinan`() {
        val blue = HIGHLIGHT_COLORS[2]
        val cards = listOf(
            passage("1", quijote, blue),
            passage("2", quijote),
            passage("3", regenta, blue),
            passage("4", quijote, blue, date = today.minusWeeks(1).minusDays(1)),
            passage("5", quijote, blue, date = today.minusWeeks(1)),
        )
        assertEquals(listOf("1", "5"), cards.ids(SavedFilters(SavedKind.HIGHLIGHTS, color = blue, since = SavedSince.WEEK, books = setOf("q"))))
        // El color no cuenta en las cintas, que no lo tienen.
        val inBookmarks = SavedFilters(SavedKind.BOOKMARKS, color = blue)
        assertFalse(inBookmarks.any)
        assertEquals(listOf("c"), (cards + page("c", quijote)).ids(inBookmarks))
    }

    @Test
    fun `solo ofrece los colores usados, en el orden de la paleta, y el elegido`() {
        val own = 0xFF123456.toInt()
        val cards = listOf(passage("1", quijote, own), passage("2", quijote, HIGHLIGHT_COLORS[3]), passage("3", quijote, HIGHLIGHT_COLORS[1]))
        fun colors(color: Int?) = cards.filtered(SavedFilters(SavedKind.HIGHLIGHTS, color = color), today, ZoneOffset.UTC).colors
        assertEquals(listOf(HIGHLIGHT_COLORS[1], HIGHLIGHT_COLORS[3], own), colors(null))
        assertEquals(listOf(HIGHLIGHT_COLORS[0], HIGHLIGHT_COLORS[1], HIGHLIGHT_COLORS[3], own), colors(HIGHLIGHT_COLORS[0]))
    }

    @Test
    fun `los libros con su cuenta, y el elegido aunque no tenga ninguno de este tipo`() {
        val cards = listOf(page("a", regenta), page("b", quijote), page("c", quijote), passage("d", regenta))
        fun books(filters: SavedFilters) = cards.filtered(filters, today, ZoneOffset.UTC).books.map { it.book.title to it.count }
        assertEquals(listOf("Don Quijote" to 2, "La Regenta" to 1), books(SavedFilters()))
        assertEquals(listOf("La Regenta" to 1), books(SavedFilters(SavedKind.HIGHLIGHTS)))
        assertEquals(listOf("Don Quijote" to 0, "La Regenta" to 1), books(SavedFilters(SavedKind.HIGHLIGHTS, books = setOf("q"))))
    }

    @Test
    fun `vacio solo si no hay ninguno de ese tipo`() {
        val cards = listOf(page("a", quijote))
        assertFalse(cards.filtered(SavedFilters(query = "nada")).empty)
        assertTrue(cards.filtered(SavedFilters(SavedKind.HIGHLIGHTS)).empty)
    }

    @Test
    fun `por libro, en orden de pagina y sin juntar capitulos que se llaman igual`() {
        val books = listOf(
            page("r1", regenta, chapter = "I", page = 3),
            page("q4", quijote, chapter = "I", page = 400),
            page("q3", quijote, chapter = "II", page = 20, progression = 0.6),
            page("q2", quijote, chapter = "II", page = 20, progression = 0.2),
            page("q1", quijote, chapter = "I", page = 8),
        ).byBook()
        assertEquals(listOf("Don Quijote", "La Regenta"), books.map { it.book.title })
        assertEquals(listOf("I", "II", "I"), books[0].chapters.map { it.chapter })
        assertEquals(listOf("q1", "q2", "q3", "q4"), books[0].chapters.flatMap { it.cards }.map { it.id })
    }
}
