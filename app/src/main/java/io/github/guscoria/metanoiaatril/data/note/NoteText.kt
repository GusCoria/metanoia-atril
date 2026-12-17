package io.github.guscoria.metanoiaatril.data.note

/** Fragmento más largo que se puede guardar en una nota (RF-NOT-008). */
const val QUOTE_MAX_CHARS = 5000

private const val TITLE_MAX_CHARS = 50
private val WHITESPACE = Regex("\\s+")

/** Título automático de una cita: sus primeras palabras, hasta 50 caracteres (RF-NOT-008). */
fun quoteTitle(quote: String): String {
    val text = quote.replace(WHITESPACE, " ").trim()
    if (text.length <= TITLE_MAX_CHARS) return text
    val cut = text.take(TITLE_MAX_CHARS - 1)
    // Se corta en un espacio para no partir palabras, salvo que la primera sea larguísima.
    val end = cut.lastIndexOf(' ').takeIf { it >= TITLE_MAX_CHARS / 2 } ?: cut.length
    return cut.take(end).trimEnd() + "…"
}

/** "Copiar como cita" (RF-SEL-002): fragmento y, debajo, "— Autor, Título". Sin datos inventados ni separadores sobrantes. */
fun quotation(fragment: String, authors: String?, title: String?): String {
    val source = listOfNotNull(authors, title).map(String::trim).filter(String::isNotEmpty).joinToString(", ")
    val text = fragment.trim()
    return if (source.isEmpty()) text else "$text\n— $source"
}
