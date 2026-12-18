package io.github.guscoria.metanoiaatril.ui.notes

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.note.NoteMarkdown
import java.text.Collator
import java.text.Normalizer

/** Texto comparable: sin mayúsculas ni acentos (docs/10, N-6). */
internal fun foldText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase()

private val DIACRITICS = Regex("\\p{Mn}+")

/** Palabras de la búsqueda; vacía si no se busca nada. */
internal fun searchWords(query: String): List<String> = foldText(query).split(' ', '\t', '\n').filter(String::isNotEmpty)

/**
 * La nota contiene todas las palabras, cada una en cualquiera de sus campos: título, texto, cita, libro, autor,
 * capítulo (actuales y originales) y etiquetas (N-6).
 */
internal fun NoteCard.matches(words: List<String>): Boolean {
    if (words.isEmpty()) return true
    val n = note
    val haystack = foldText(
        listOfNotNull(
            n.title, NoteMarkdown.plainText(n.content), n.quote,
            n.linkedBookTitle, n.linkedBookAuthors, n.linkedChapter,
            n.bookTitle, n.bookAuthors, n.chapter,
        ).joinToString("\n") + tags.joinToString("\n", prefix = "\n") { it.name },
    )
    return words.all { it in haystack }
}

/** Notas de un capítulo; [chapter] null si no tienen. */
data class ChapterNotes(val chapter: String?, val cards: List<NoteCard>)

sealed interface NoteSection {
    val chapters: List<ChapterNotes>

    data class Book(val book: BookEntity, override val chapters: List<ChapterNotes>) : NoteSection

    /** Su libro ya no está en la biblioteca: cada ficha conserva sus datos (RF-NOT-015). */
    data class Unavailable(override val chapters: List<ChapterNotes>) : NoteSection

    data class NoBook(override val chapters: List<ChapterNotes>) : NoteSection
}

/**
 * Vista por libro (RF-NOT-015, N-9): libros por título y, dentro, capítulos en el orden de sus páginas, las notas sin
 * página al final. Después, "Libros no disponibles" y "Sin libro". Cada nota aparece una sola vez.
 */
internal fun groupByBook(cards: List<NoteCard>, collator: Collator = Collator.getInstance()): List<NoteSection> {
    // La página solo vale en el libro donde se creó la nota.
    val page = { card: NoteCard -> card.note.page?.takeIf { card.note.inOriginalBook } ?: Int.MAX_VALUE }
    val inOrder = compareBy(page).thenBy { it.note.createdAt }
    fun chapters(list: List<NoteCard>) = list.groupBy { it.note.linkedChapter }
        .map { (chapter, notes) -> ChapterNotes(chapter, notes.sortedWith(inOrder)) }
        .sortedBy { chapter -> chapter.cards.minOf(page) }
    val byTitle = compareBy(collator) { card: NoteCard -> card.note.linkedBookTitle.orEmpty() }

    val (linked, free) = cards.partition { it.note.linkedBookHash != null }
    val (available, unavailable) = linked.partition { it.book != null }
    return buildList {
        available.groupBy { it.book!! }.entries
            .sortedWith(compareBy(collator) { it.key.title })
            .forEach { (book, notes) -> add(NoteSection.Book(book, chapters(notes))) }
        if (unavailable.isNotEmpty()) {
            add(NoteSection.Unavailable(listOf(ChapterNotes(null, unavailable.sortedWith(byTitle.then(inOrder))))))
        }
        if (free.isNotEmpty()) add(NoteSection.NoBook(listOf(ChapterNotes(null, free.sortedByDescending { it.note.createdAt }))))
    }
}
