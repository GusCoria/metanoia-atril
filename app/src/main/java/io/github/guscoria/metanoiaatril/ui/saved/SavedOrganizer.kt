package io.github.guscoria.metanoiaatril.ui.saved

import io.github.guscoria.metanoiaatril.data.book.spanishCollator
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.foldText
import io.github.guscoria.metanoiaatril.data.highlight.HIGHLIGHT_COLORS
import io.github.guscoria.metanoiaatril.data.searchWords
import java.text.Collator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Lo que enseña «Mis marcadores»: las cintas o los resaltados (RF-MAR-001). */
enum class SavedKind { BOOKMARKS, HIGHLIGHTS }

/** Un marcador o un resaltado, con su libro, que está en la biblioteca y tiene su archivo (RF-MAR-007). */
sealed interface SavedCard {
    val id: String
    val book: BookEntity
    val chapter: String?
    val page: Int?
    val createdAt: Long

    /** Avance dentro de su archivo del EPUB: ordena los de una misma página. */
    val progression: Double?

    data class Page(val bookmark: BookmarkEntity, override val book: BookEntity, override val progression: Double? = null) : SavedCard {
        override val id get() = bookmark.id
        override val chapter get() = bookmark.chapter
        override val page get() = bookmark.page
        override val createdAt get() = bookmark.createdAt
    }

    data class Passage(val highlight: HighlightEntity, override val book: BookEntity, override val progression: Double? = null) : SavedCard {
        override val id get() = highlight.id
        override val chapter get() = highlight.chapter
        override val page get() = highlight.page
        override val createdAt get() = highlight.createdAt
    }
}

private val SavedCard.kind get() = if (this is SavedCard.Page) SavedKind.BOOKMARKS else SavedKind.HIGHLIGHTS

/** Fecha de creación (docs/14, MA-12): desde el mismo día de la semana, el mes o el año pasados. */
enum class SavedSince {
    WEEK, MONTH, YEAR;

    fun start(today: LocalDate): LocalDate = when (this) {
        WEEK -> today.minusWeeks(1)
        MONTH -> today.minusMonths(1)
        YEAR -> today.minusYears(1)
    }
}

/** Vista, búsqueda y filtros (RF-MAR-002). Tienen que cumplirse todos; con varios libros, basta con uno. */
data class SavedFilters(
    val kind: SavedKind = SavedKind.BOOKMARKS,
    /** Por libro y capítulo, en vez de los más recientes primero. */
    val byBook: Boolean = false,
    val query: String = "",
    /** Solo se aplica a los resaltados. */
    val color: Int? = null,
    val since: SavedSince? = null,
    /** Huellas de los libros. */
    val books: Set<String> = emptySet(),
) {
    /** Algo distinto de la búsqueda reduce la lista. */
    val any get() = since != null || books.isNotEmpty() || (color != null && kind == SavedKind.HIGHLIGHTS)
}

data class BookCount(val book: BookEntity, val count: Int)

/** [colors] y [books]: entre los que se puede filtrar, contando todos los de su tipo. [empty]: no hay ninguno, con filtros o sin ellos. */
data class SavedList(val cards: List<SavedCard>, val colors: List<Int>, val books: List<BookCount>, val empty: Boolean)

internal fun List<SavedCard>.filtered(
    filters: SavedFilters,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    collator: Collator = spanishCollator(),
): SavedList {
    val ofKind = filter { it.kind == filters.kind }
    val words = searchWords(filters.query)
    val from = filters.since?.start(today)
    val color = filters.color.takeIf { filters.kind == SavedKind.HIGHLIGHTS }
    val used = ofKind.mapNotNullTo(HashSet()) { (it as? SavedCard.Passage)?.highlight?.color }
    // Lo elegido sigue a la vista aunque ya no quede ninguno, para poder quitarlo: el color, aquí, y los libros, abajo.
    color?.let(used::add)
    return SavedList(
        cards = ofKind.filter { card ->
            (color == null || (card as SavedCard.Passage).highlight.color == color) &&
                (filters.books.isEmpty() || card.book.contentHash in filters.books) &&
                (from == null || !Instant.ofEpochMilli(card.createdAt).atZone(zone).toLocalDate().isBefore(from)) &&
                card.matches(words)
        }.sortedByDescending { it.createdAt },
        // Los de la paleta, en su orden.
        colors = used.sortedBy { own -> HIGHLIGHT_COLORS.indexOf(own).let { if (it < 0) HIGHLIGHT_COLORS.size else it } },
        books = filter { it.kind == filters.kind || it.book.contentHash in filters.books }
            .groupBy { it.book.contentHash }.values
            .map { own -> BookCount(own.first().book, own.count { it.kind == filters.kind }) }
            .sortedWith(compareBy(collator) { it.book.title }),
        empty = ofKind.isEmpty(),
    )
}

/** Todas las palabras, cada una en cualquiera de sus campos: libro, autor, capítulo y texto; en las cintas, también título y descripción. */
private fun SavedCard.matches(words: List<String>): Boolean {
    if (words.isEmpty()) return true
    val own = when (this) {
        is SavedCard.Page -> listOf(bookmark.title, bookmark.description, bookmark.pageText)
        is SavedCard.Passage -> listOf(highlight.text)
    }
    val haystack = foldText((own + listOfNotNull(book.title, book.authors, chapter)).joinToString("\n"))
    return words.all { it in haystack }
}

/** Los seguidos de un capítulo; [chapter], null si no tienen. */
data class SavedChapter(val chapter: String?, val cards: List<SavedCard>)

data class SavedBook(val book: BookEntity, val chapters: List<SavedChapter>)

/**
 * Libros por título y, dentro, en orden de página. Un capítulo se corta al cambiar de nombre: los que se llaman igual en
 * dos partes del libro («I» y «I») no se mezclan.
 */
internal fun List<SavedCard>.byBook(collator: Collator = spanishCollator()): List<SavedBook> =
    groupBy { it.book.contentHash }.values
        .sortedWith(compareBy(collator) { it.first().book.title })
        .map { cards ->
            val chapters = mutableListOf<Pair<String?, MutableList<SavedCard>>>()
            cards.sortedWith(compareBy({ it.page ?: Int.MAX_VALUE }, { it.progression }, { it.createdAt })).forEach { card ->
                if (chapters.lastOrNull()?.first != card.chapter || chapters.isEmpty()) chapters += card.chapter to mutableListOf()
                chapters.last().second += card
            }
            SavedBook(cards.first().book, chapters.map { (chapter, own) -> SavedChapter(chapter, own) })
        }
