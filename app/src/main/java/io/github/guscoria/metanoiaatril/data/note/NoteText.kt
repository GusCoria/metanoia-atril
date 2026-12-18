package io.github.guscoria.metanoiaatril.data.note

/** Fragmento más largo que se puede guardar en una nota (RF-NOT-008). */
const val QUOTE_MAX_CHARS = 5000

/** RF-NOT-008. */
const val TITLE_MAX_CHARS = 50
private const val TITLE_MAX_WORDS = 8
private val WHITESPACE = Regex("\\s+")

/**
 * Título automático (RF-NOT-007): las primeras ocho palabras, con su puntuación, sin pasar de 50 caracteres ni cortar
 * palabras. Las citas sin texto propio lo toman de la cita (docs/08).
 */
fun autoTitle(text: String): String {
    val words = text.trim().split(WHITESPACE).filter(String::isNotEmpty).take(TITLE_MAX_WORDS)
    var title = ""
    for (word in words) {
        val longer = if (title.isEmpty()) word else "$title $word"
        if (longer.length > TITLE_MAX_CHARS) break
        title = longer
    }
    // Solo si la primera palabra no cabe entera: no hay otra forma de respetar el límite.
    return title.ifEmpty { words.firstOrNull()?.take(TITLE_MAX_CHARS).orEmpty() }
}

/** "Copiar como cita" (RF-SEL-002): fragmento y, debajo, "— Autor, Título". Sin datos inventados ni separadores sobrantes. */
fun quotation(fragment: String, authors: String?, title: String?): String {
    val source = listOfNotNull(authors, title).map(String::trim).filter(String::isNotEmpty).joinToString(", ")
    val text = fragment.trim()
    return if (source.isEmpty()) text else "$text\n— $source"
}

/** RF-NOT-013. */
const val TAG_MAX_CHARS = 20

/** Nombre de etiqueta sin espacios al principio ni al final, y con uno solo entre palabras (RF-NOT-014). */
fun normalizeTag(name: String): String = name.trim().replace(WHITESPACE, " ")

/** Dos etiquetas con la misma clave son la misma: no se distinguen mayúsculas (RF-NOT-014). */
fun tagKey(name: String): String = normalizeTag(name).lowercase()
