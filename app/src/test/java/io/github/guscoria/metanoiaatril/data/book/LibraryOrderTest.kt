package io.github.guscoria.metanoiaatril.data.book

import io.github.guscoria.metanoiaatril.data.db.BookEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryOrderTest {
    private val collator = spanishCollator()

    private fun book(
        title: String,
        authors: String? = null,
        added: Long = 0,
        lastRead: Long? = null,
        started: Boolean = lastRead != null,
        finished: Long? = null,
        language: String? = null,
        publisher: String? = null,
    ) = BookEntity(
        contentHash = title,
        title = title,
        authors = authors,
        language = language,
        publisher = publisher,
        coverPath = null,
        storageLocation = StorageLocation.entries.first(),
        fileUri = "file:///$title",
        addedAt = added,
        lastReadAt = lastRead,
        locatorJson = if (started) "{}" else null,
        finishedAt = finished,
    )

    private val byTitle = LibrarySort(SortField.TITLE, ascending = true)

    private fun List<BookEntity>.titles(sort: LibrarySort, filters: LibraryFilters = LibraryFilters()) =
        arranged(sort, filters, collator).map { it.title }

    @Test
    fun titleUsesSpanishRules() {
        val books = listOf(book("Oso"), book("ñu"), book("Árbol"), book("nube"), book("azul"), book("El idiota"))
        assertEquals(
            listOf("Árbol", "azul", "El idiota", "nube", "ñu", "Oso"),
            books.titles(LibrarySort(SortField.TITLE, ascending = true)),
        )
        assertEquals(
            listOf("Oso", "ñu", "nube", "El idiota", "azul", "Árbol"),
            books.titles(LibrarySort(SortField.TITLE, ascending = false)),
        )
    }

    @Test
    fun authorUsesFirstAuthorAndPutsUnknownLast() {
        val books = listOf(
            book("C", authors = "Zola"),
            book("B", authors = null),
            book("A", authors = "Ángel, Zúñiga"),
            book("D", authors = "Borges"),
        )
        assertEquals(listOf("A", "D", "C", "B"), books.titles(LibrarySort(SortField.AUTHOR, ascending = true)))
        assertEquals(listOf("C", "D", "A", "B"), books.titles(LibrarySort(SortField.AUTHOR, ascending = false)))
    }

    @Test
    fun anotherEditionHasTheSameTitleAndFirstAuthor() {
        val idiot = book("El idiota", authors = "Fiódor Dostoyevski")
        assertEquals(true, idiot.isSameWork(" EL IDIOTA ", "Fiodor Dostoyevski, Una Traductora"))
        assertEquals(false, idiot.isSameWork("El idiota", "Otra Persona"))
        assertEquals(false, idiot.isSameWork("El idiota", null))
        assertEquals(false, idiot.isSameWork("El jugador", "Fiódor Dostoyevski"))
        assertEquals(true, book("Anónimo").isSameWork("anonimo", null))
    }

    @Test
    fun addedDateBothWays() {
        val books = listOf(book("b", added = 2), book("a", added = 1), book("c", added = 3))
        assertEquals(listOf("a", "b", "c"), books.titles(LibrarySort(SortField.ADDED, ascending = true)))
        assertEquals(listOf("c", "b", "a"), books.titles(LibrarySort(SortField.ADDED, ascending = false)))
    }

    @Test
    fun lastReadKeepsFinishedAndUnopenedLast() {
        val books = listOf(
            book("nuevo viejo", added = 1),
            book("terminado", lastRead = 50, finished = 50),
            book("leído hace poco", lastRead = 40),
            book("nuevo reciente", added = 2),
            book("leído antes", lastRead = 10),
        )
        assertEquals(
            listOf("leído hace poco", "leído antes", "nuevo reciente", "nuevo viejo", "terminado"),
            books.titles(LibrarySort(SortField.LAST_READ, ascending = false)),
        )
        assertEquals(
            listOf("leído antes", "leído hace poco", "nuevo reciente", "nuevo viejo", "terminado"),
            books.titles(LibrarySort(SortField.LAST_READ, ascending = true)),
        )
    }

    @Test
    fun finishedMixWithOthersOutsideLastRead() {
        val books = listOf(book("b", finished = 1, lastRead = 1), book("a"), book("c"))
        assertEquals(listOf("a", "b", "c"), books.titles(LibrarySort(SortField.TITLE, ascending = true)))
    }

    @Test
    fun filterByState() {
        val books = listOf(
            book("sin empezar"),
            book("en progreso", lastRead = 5),
            book("terminado", lastRead = 9, finished = 9),
            // Abierto alguna vez y reiniciado con "Empezar a leer de nuevo": vuelve a estar sin empezar.
            book("reiniciado", lastRead = 7, started = false),
        )
        val sort = LibrarySort(SortField.TITLE, ascending = true)
        assertEquals(listOf("reiniciado", "sin empezar"), books.titles(sort, LibraryFilters(state = StateFilter.NOT_STARTED)))
        assertEquals(listOf("en progreso"), books.titles(sort, LibraryFilters(state = StateFilter.IN_PROGRESS)))
        assertEquals(listOf("terminado"), books.titles(sort, LibraryFilters(state = StateFilter.FINISHED)))
        assertEquals(4, books.titles(sort).size)
    }

    @Test
    fun `favoritos se combinan con el estado`() {
        val books = listOf(
            book("favorito leyendo", lastRead = 2).copy(favorite = true),
            book("favorito sin empezar").copy(favorite = true),
            book("leyendo", lastRead = 1),
        )
        val sort = LibrarySort(SortField.TITLE, ascending = true)
        assertEquals(listOf("favorito leyendo", "favorito sin empezar"), books.titles(sort, LibraryFilters(favorites = true)))
        assertEquals(
            listOf("favorito leyendo"),
            books.titles(sort, LibraryFilters(favorites = true, state = StateFilter.IN_PROGRESS)),
        )
        assertEquals(3, books.titles(sort).size)
    }

    private val shelf = listOf(
        book("El extranjero", authors = "Albert Camus", language = "es", publisher = "Alianza"),
        book("La peste", authors = "Albert Camus", language = "es-MX", publisher = "Edhasa, Alianza"),
        book("Les misérables", authors = "Victor Hugo", language = "fr"),
        book("Obras juntas", authors = "Victor Hugo, Albert Camus", language = "en", publisher = "Penguin"),
        book("Anónimo"),
    )

    @Test
    fun searchIgnoresCaseAndAccentsAndNeedsEveryWord() {
        assertEquals(listOf("Les misérables"), shelf.titles(byTitle, LibraryFilters(query = "MISERABLES")))
        assertEquals(listOf("El extranjero", "La peste", "Obras juntas"), shelf.titles(byTitle, LibraryFilters(query = "camus")))
        assertEquals(listOf("La peste"), shelf.titles(byTitle, LibraryFilters(query = "camus edhasa")))
        assertEquals(emptyList<String>(), shelf.titles(byTitle, LibraryFilters(query = "camus tolstói")))
        assertEquals(5, shelf.titles(byTitle, LibraryFilters(query = "   ")).size)
    }

    @Test
    fun valuesInsideASectionAddUpAndSectionsNarrowDown() {
        val hugoOrCamus = LibraryFilters(authors = setOf("Victor Hugo", "Albert Camus"))
        assertEquals(listOf("El extranjero", "La peste", "Les misérables", "Obras juntas"), shelf.titles(byTitle, hugoOrCamus))
        assertEquals(listOf("El extranjero", "La peste"), shelf.titles(byTitle, hugoOrCamus.copy(languages = setOf("es"))))
        assertEquals(listOf("La peste"), shelf.titles(byTitle, hugoOrCamus.copy(languages = setOf("es"), query = "peste")))
        assertEquals(listOf("El extranjero", "La peste"), shelf.titles(byTitle, LibraryFilters(publishers = setOf("Alianza"))))
    }

    @Test
    fun facetsSplitNamesGroupRegionsAndSkipMissingValues() {
        val facets = shelf.facets(collator)
        assertEquals(listOf(FilterOption("Albert Camus", 3), FilterOption("Victor Hugo", 2)), facets.authors)
        assertEquals(listOf(FilterOption("en", 1), FilterOption("es", 2), FilterOption("fr", 1)), facets.languages)
        assertEquals(listOf(FilterOption("Alianza", 2), FilterOption("Edhasa", 1), FilterOption("Penguin", 1)), facets.publishers)
    }

    @Test
    fun spellingsOfTheSameValueCountAsOne() {
        val books = listOf(
            book("a", publisher = "ePubLibre"),
            book("b", publisher = "ePubLibre"),
            book("c", publisher = "Epublibre"),
        )
        assertEquals(listOf(FilterOption("ePubLibre", 3)), books.facets(collator).publishers)
        assertEquals(listOf("a", "b", "c"), books.titles(byTitle, LibraryFilters(publishers = setOf("ePubLibre"))))
    }
}
