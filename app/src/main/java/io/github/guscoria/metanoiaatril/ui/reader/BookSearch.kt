package io.github.guscoria.metanoiaatril.ui.reader

import android.graphics.RectF
import kotlin.math.ceil
import org.readium.r2.shared.publication.Locator

/** Aparición de lo buscado; [page] es la página del libro, null si no se sabe. */
data class SearchHit(val locator: Locator, val page: Int?)

/** Búsqueda dentro del libro abierto (docs/14, etapa 1). Vive con el libro: no se guarda. */
data class BookSearch(
    val query: String,
    val wholeWord: Boolean,
    val hits: List<SearchHit> = emptyList(),
    val running: Boolean = true,
    /** Había más de [MAX_SEARCH_HITS] (MA-4). */
    val limited: Boolean = false,
    /** No se pudo leer el libro entero. */
    val failed: Boolean = false,
    /** Resultado abierto en la página. */
    val current: Int? = null,
    /** Dónde se leía antes de abrir el primer resultado (MA-5). */
    val origin: Locator? = null,
) {
    /** Si estos resultados son los de lo que hay ahora en la pantalla de búsqueda. */
    fun isFor(text: String, wholeWord: Boolean) = query == text.trim() && this.wholeWord == wholeWord
}

/** La búsqueda que ve la pantalla. */
data class SearchControls(
    val search: BookSearch?,
    /** La lista de resultados está a la vista. */
    val open: Boolean,
    /** Dónde ha quedado el resultado abierto, en píxeles de la ventana; null si no se sabe o ya no importa. */
    val foundArea: RectF?,
    /** «he» no encuentra «hecho» ni «noche». Apagado al abrir el libro. */
    val wholeWord: Boolean,
    val onOpen: () -> Unit,
    val onClose: () -> Unit,
    val onSearch: (String) -> Unit,
    val onWholeWord: (Boolean) -> Unit,
    /** Abre en la página el resultado de ese índice. Con read, TalkBack pasa a leer el texto; sin él, sigue en la barra. */
    val onHit: (index: Int, read: Boolean) -> Unit,
    /** Vuelve a donde se leía; los resultados siguen en la lista. */
    val onReturn: () -> Unit,
    /** Termina la búsqueda sin moverse de la página. */
    val onEnd: () -> Unit,
    /** El usuario ya manda sobre los controles: dejan de apartarse. */
    val onFoundSeen: () -> Unit,
)

/** Una sola letra solo sirve como palabra completa: «a», «y» (MA-2). */
internal fun tooShortToSearch(query: String, wholeWord: Boolean) = query.length < if (wholeWord) 1 else 2

/** Más allá, buscar «de» en todo un libro tarda mucho y la lista no sirve (MA-4). */
internal const val MAX_SEARCH_HITS = 500

/** Página de un punto de un archivo ([progression], de 0 a 1), con la misma cuenta que el pie. [pages]: las del archivo. */
internal fun hitPage(progression: Double, pages: List<Int>): Int? = pages.getOrNull(ceil(progression * (pages.size - 1)).toInt())

/** Lo que va antes del resultado en la lista: unas palabras de su misma frase, sin cortar ninguna. */
internal fun hitLead(before: String): String {
    val tail = before.takeLast(LEAD_CHARS)
    SENTENCE_END.findAll(tail).lastOrNull()?.let { return tail.substring(it.range.last + 1) }
    return if (tail.length == before.length) tail else "…" + tail.substringAfter(' ')
}

private const val LEAD_CHARS = 45
private val SENTENCE_END = Regex("[.!?…][»”\"')]*\\s+")
