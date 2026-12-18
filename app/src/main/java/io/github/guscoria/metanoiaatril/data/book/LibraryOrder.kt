package io.github.guscoria.metanoiaatril.data.book

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import java.text.Collator
import java.util.Locale

/** Criterios de orden de la biblioteca (RF-BIB-003). */
enum class SortField { ADDED, TITLE, AUTHOR, LAST_READ }

data class LibrarySort(val field: SortField = SortField.LAST_READ, val ascending: Boolean = false)

/** Estados de lectura que se pueden filtrar (RF-BIB-002, RF-BIB-005). */
enum class StateFilter { NOT_STARTED, IN_PROGRESS, FINISHED }

internal val BookEntity.isStarted get() = locatorJson != null

private val BookEntity.state
    get() = when {
        finishedAt != null -> StateFilter.FINISHED
        isStarted -> StateFilter.IN_PROGRESS
        else -> StateFilter.NOT_STARTED
    }

/** Primer autor tal como lo declara el EPUB (O-5); null si no hay. */
private val BookEntity.firstAuthor get() = authors?.substringBefore(", ")?.takeIf { it.isNotBlank() }

/** Español sin distinguir mayúsculas; los acentos solo desempatan (O-6). */
fun spanishCollator(): Collator = Collator.getInstance(Locale.forLanguageTag("es")).apply { strength = Collator.SECONDARY }

/**
 * Filtra por estado y ordena (decisiones O-3, O-4, O-5 y O-6 de docs/11).
 * Los libros sin el dato del criterio (sin autor, nunca abiertos) van al final en los dos sentidos.
 */
fun List<BookEntity>.arranged(sort: LibrarySort, filter: StateFilter?, collator: Collator): List<BookEntity> {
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
    return (if (filter == null) this else filter { it.state == filter }).sortedWith(comparator)
}
