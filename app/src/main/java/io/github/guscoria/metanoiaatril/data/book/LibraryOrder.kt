package io.github.guscoria.metanoiaatril.data.book

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.foldText
import io.github.guscoria.metanoiaatril.data.searchWords
import java.text.Collator
import java.util.Locale

/** Criterios de orden de la biblioteca (RF-BIB-003). */
enum class SortField { ADDED, TITLE, AUTHOR, LAST_READ }

data class LibrarySort(val field: SortField = SortField.LAST_READ, val ascending: Boolean = false)

/** Estados de lectura que se pueden filtrar (RF-BIB-002, RF-BIB-005). */
enum class StateFilter { NOT_STARTED, IN_PROGRESS, FINISHED }

/**
 * Búsqueda y filtros de la biblioteca (RF-BIB-004, RF-BIB-005; docs/11, B-1..B-9).
 * Dentro de un conjunto basta con un valor; entre conjuntos tienen que cumplirse todos.
 * [languages] lleva claves de [languageKey].
 */
data class LibraryFilters(
    val state: StateFilter? = null,
    /** Solo los favoritos (docs/11, F-3). */
    val favorites: Boolean = false,
    /** Id de la colección abierta (docs/11, C-3); la aplica LibraryViewModel, que conoce sus libros, y no [arranged]. */
    val collection: String? = null,
    val query: String = "",
    val authors: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
    val publishers: Set<String> = emptySet(),
) {
    /** Algo distinto de la búsqueda reduce la lista. */
    val any get() = state != null || favorites || collection != null || authors.isNotEmpty() || languages.isNotEmpty() || publishers.isNotEmpty()
}

/** Un valor de una sección de filtros, con cuántos libros lo tienen. */
data class FilterOption(val value: String, val count: Int)

data class LibraryFacets(val authors: List<FilterOption>, val languages: List<FilterOption>, val publishers: List<FilterOption>)

/** Autores y editoriales se guardan unidos por ", " (BookImporter). */
private fun String?.splitNames() = this?.split(", ")?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()

val BookEntity.authorList get() = authors.splitNames()
val BookEntity.publisherList get() = publisher.splitNames()

/**
 * Mismo título y mismo primer autor, sin mirar mayúsculas ni acentos: probablemente otra edición (docs/11, D-2).
 * Si solo uno de los dos declara autor, no se sospecha.
 */
internal fun BookEntity.isSameWork(otherTitle: String, otherAuthors: String?): Boolean {
    fun key(title: String, authors: String?) = foldText(title.trim()) to authors.splitNames().firstOrNull()?.let(::foldText)
    return key(title, authors) == key(otherTitle, otherAuthors)
}

/** Idioma sin región: "es-MX" y "es" cuentan como el mismo (B-6). */
val BookEntity.languageKey get() = language?.let { Locale.forLanguageTag(it).language.ifEmpty { null } ?: it.lowercase() }

/**
 * Valores presentes en la biblioteca, con su número de libros, en orden alfabético (B-3, B-5, B-9).
 * Las grafías que solo cambian en mayúsculas o acentos («ePubLibre», «Epublibre») son un solo valor,
 * mostrado con la más usada.
 */
fun List<BookEntity>.facets(collator: Collator): LibraryFacets {
    fun options(values: (BookEntity) -> List<String>) = flatMap { book -> values(book).distinctBy(::foldText) }
        .groupBy(::foldText)
        .map { (_, spellings) ->
            val shown = spellings.groupingBy { it }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy(collator) { it.key })
                .first().key
            FilterOption(shown, spellings.size)
        }
        .sortedWith(compareBy(collator) { it.value })
    return LibraryFacets(options { it.authorList }, options { listOfNotNull(it.languageKey) }, options { it.publisherList })
}

/** Todas las palabras están en el título, los autores o la editorial, sin mirar mayúsculas ni acentos (B-2). */
private fun BookEntity.matches(words: List<String>): Boolean {
    if (words.isEmpty()) return true
    val haystack = foldText(listOfNotNull(title, authors, publisher).joinToString("\n"))
    return words.all { it in haystack }
}

/** Coincide con alguno de los valores elegidos, con cualquiera de sus grafías. */
private fun List<String>.anyIn(chosen: Set<String>) = chosen.isEmpty() || chosen.map(::foldText).let { keys -> any { foldText(it) in keys } }

private fun BookEntity.passes(filters: LibraryFilters, words: List<String>) =
    (filters.state == null || state == filters.state) &&
        (!filters.favorites || favorite) &&
        authorList.anyIn(filters.authors) &&
        (filters.languages.isEmpty() || languageKey in filters.languages) &&
        publisherList.anyIn(filters.publishers) &&
        matches(words)

internal val BookEntity.isStarted get() = locatorJson != null

private val BookEntity.state
    get() = when {
        finishedAt != null -> StateFilter.FINISHED
        isStarted -> StateFilter.IN_PROGRESS
        else -> StateFilter.NOT_STARTED
    }

/** Primer autor tal como lo declara el EPUB (O-5); null si no hay. */
private val BookEntity.firstAuthor get() = authorList.firstOrNull()

/** Español sin distinguir mayúsculas; los acentos solo desempatan (O-6). */
fun spanishCollator(): Collator = Collator.getInstance(Locale.forLanguageTag("es")).apply { strength = Collator.SECONDARY }

/**
 * Busca, filtra y ordena (decisiones O-3, O-4, O-5 y O-6 de docs/11).
 * Los libros sin el dato del criterio (sin autor, nunca abiertos) van al final en los dos sentidos.
 */
fun List<BookEntity>.arranged(sort: LibrarySort, filters: LibraryFilters, collator: Collator): List<BookEntity> {
    val byTitle = Comparator<BookEntity> { a, b -> collator.compare(a.title, b.title) }
    val tieBreak = byTitle.thenBy { it.addedAt }
    fun <T : Comparable<T>> keyed(key: (BookEntity) -> T?) = Comparator<BookEntity> { a, b ->
        val ka = key(a)
        val kb = key(b)
        when {
            ka == null && kb == null -> 0
            ka == null -> 1
            kb == null -> -1
            sort.ascending -> ka.compareTo(kb)
            else -> kb.compareTo(ka)
        }
    }
    val comparator = when (sort.field) {
        SortField.ADDED -> keyed { it.addedAt }.then(tieBreak)
        SortField.TITLE -> (if (sort.ascending) byTitle else byTitle.reversed()).thenBy { it.addedAt }
        SortField.AUTHOR -> Comparator<BookEntity> { a, b ->
            val ka = a.firstAuthor
            val kb = b.firstAuthor
            when {
                ka == null && kb == null -> 0
                ka == null -> 1
                kb == null -> -1
                else -> collator.compare(ka, kb).let { if (sort.ascending) it else -it }
            }
        }.then(tieBreak)
        // Terminados al final solo aquí (O-3); los nunca abiertos, entre ellos del más reciente al más antiguo (O-4).
        SortField.LAST_READ -> compareBy<BookEntity> { it.finishedAt != null }
            .then(keyed { it.lastReadAt })
            .thenByDescending { it.addedAt }
    }
    val words = searchWords(filters.query)
    return filter { it.passes(filters, words) }.sortedWith(comparator)
}
