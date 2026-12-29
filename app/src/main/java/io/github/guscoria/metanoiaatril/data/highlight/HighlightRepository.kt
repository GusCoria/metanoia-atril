package io.github.guscoria.metanoiaatril.data.highlight

import androidx.annotation.ColorInt
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightDao
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.db.OLD_BLUE
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.readium.r2.shared.publication.Locator

/**
 * Colores de resaltado (docs/10, N-11): amarillo, verde, azul, rosa y naranja, iguales en todos los temas. El azul es
 * el "azul vivo" de N-20: el anterior, [OLD_BLUE], apenas se veía en Tinta azul.
 */
val HIGHLIGHT_COLORS: List<Int> = listOf(0xFFF4DA72, 0xFFA9D8A0, 0xFF5E9EE6, 0xFFF0AFC6, 0xFFF3B983).map { it.toInt() }

/** Colores propios de resaltado que se guardan (docs/08, M-6). */
const val MAX_OWN_COLORS = 5

@Singleton
class HighlightRepository @Inject constructor(
    private val dao: HighlightDao,
    private val dataStore: DataStore<Preferences>,
) {
    fun observeForBook(bookHash: String): Flow<List<HighlightEntity>> = dao.observeForBook(bookHash)

    /** Los de todos los libros, también los que ya no están en la biblioteca (RF-MAR-007). */
    fun observeAll(): Flow<List<HighlightEntity>> = dao.observeAll()

    suspend fun get(id: String): HighlightEntity? = dao.get(id)

    /** Color de "Resaltar": el último elegido; al principio, amarillo (N-12). */
    val lastColor: Flow<Int> = dataStore.data.map { prefs ->
        prefs[LAST_COLOR]?.let { if (it == OLD_BLUE) HIGHLIGHT_COLORS[2] else it } ?: HIGHLIGHT_COLORS.first()
    }

    /** Colores propios (RF-MAR-003), del más antiguo al más nuevo. */
    val ownColors: Flow<List<Int>> = dataStore.data.map { ownColorsOf(it[OWN_COLORS]) }

    /** Con la lista llena sustituye al más antiguo. */
    suspend fun addOwnColor(@ColorInt color: Int) {
        if (color in HIGHLIGHT_COLORS) return
        dataStore.edit { prefs -> prefs[OWN_COLORS] = ownColorsOf(prefs[OWN_COLORS]).let { if (color in it) it else it + color }.toSetting() }
    }

    /** Lo quita de la lista; sus resaltados siguen igual. */
    suspend fun removeOwnColor(@ColorInt color: Int) {
        dataStore.edit { prefs -> prefs[OWN_COLORS] = (ownColorsOf(prefs[OWN_COLORS]) - color).toSetting() }
    }

    /** Resalta el fragmento de [locator] y recuerda el color para la próxima vez. */
    suspend fun create(book: BookEntity, locator: Locator, @ColorInt color: Int, chapter: String?): String {
        val now = System.currentTimeMillis()
        val highlight = HighlightEntity(
            id = UUID.randomUUID().toString(),
            bookHash = book.contentHash,
            locatorJson = locator.toJSON().toString(),
            text = locator.text.highlight.orEmpty().trim(),
            color = color,
            chapter = chapter,
            page = locator.locations.position,
            createdAt = now,
            modifiedAt = now,
        )
        dao.insert(highlight)
        dataStore.edit { it[LAST_COLOR] = color }
        return highlight.id
    }

    /** Cambia el color (RF-MAR-004); también pasa a ser el de "Resaltar". */
    suspend fun setColor(id: String, @ColorInt color: Int) {
        dao.setColor(id, color, System.currentTimeMillis())
        dataStore.edit { it[LAST_COLOR] = color }
    }

    /** Amplía el resaltado a [locator], que lo contiene (docs/10, N-19). */
    suspend fun extend(id: String, locator: Locator) {
        // El hueco entre los dos viene del EPUB, con la sangría del párrafo: en el texto basta un salto de línea.
        val text = locator.text.highlight.orEmpty().trim().replace(LINE_BREAK, "\n")
        dao.setRange(id, locator.toJSON().toString(), text, locator.locations.position, System.currentTimeMillis())
    }

    /** Elimina sin papelera (RF-MAR-008); devuelve lo eliminado para poder deshacerlo. */
    suspend fun delete(id: String): HighlightEntity? = dao.get(id)?.also { dao.delete(id) }

    /** Varios a la vez (RF-MAR-009); para deshacerlo, [restore]. */
    suspend fun delete(highlights: List<HighlightEntity>) = dao.delete(*highlights.map { it.id }.toTypedArray())

    suspend fun restore(highlights: List<HighlightEntity>) = dao.insert(*highlights.toTypedArray())

    companion object {
        private val LAST_COLOR = intPreferencesKey("highlight_last_color")
        internal val OWN_COLORS = stringPreferencesKey("highlight_own_colors")
    }
}

/** Código de seis cifras de un color, sin «#»: 9FD3C7. */
fun colorCode(@ColorInt color: Int): String = "%06X".format(Locale.ROOT, color and 0xFFFFFF)

/** Lo contrario de [colorCode]; siempre opaco. */
@ColorInt
fun colorOf(code: String): Int = code.toInt(16) or 0xFF000000.toInt()

/** Puede venir de una copia de seguridad: si no son códigos, lanza NumberFormatException. */
internal fun ownColorsOf(setting: String?): List<Int> = setting.orEmpty().split(',').filter(String::isNotEmpty).map(::colorOf)

/** Solo los más nuevos que caben. */
internal fun List<Int>.toSetting(): String = takeLast(MAX_OWN_COLORS).joinToString(",", transform = ::colorCode)

/** Al restaurar una copia: los de aquí se quedan, y los de la copia ocupan el sitio libre como más antiguos (docs/14, MA-14). */
internal fun mergedOwnColors(here: String?, copy: String?): String = ownColorsOf(here).let { own -> (ownColorsOf(copy) - own.toSet() + own).toSetting() }

/**
 * La selección [inner] cae dentro de este resaltado (docs/10, N-17). Readium guarda unos caracteres de contexto antes
 * y después: se comparan para no confundir dos apariciones del mismo texto. Hay que comprobar aparte que el capítulo
 * (href) sea el mismo. Los espacios se igualan: entre párrafos, el texto resaltado y el contexto no los escriben igual.
 */
internal fun Locator.Text.encloses(inner: Locator.Text): Boolean {
    val text = inner.highlight.spaced().trim().ifEmpty { return false }
    val outer = highlight.spaced()
    // El contexto de la selección incluye los espacios de sus bordes, que no forman parte de [text].
    val innerBefore = (inner.before.orEmpty() + inner.highlight.orEmpty().takeWhile(Char::isWhitespace)).spaced()
    val innerAfter = (inner.highlight.orEmpty().takeLastWhile(Char::isWhitespace) + inner.after.orEmpty()).spaced()
    var start = outer.indexOf(text)
    while (start >= 0) {
        val left = (before.orEmpty() + outer.substring(0, start)).spaced()
        val right = (outer.substring(start + text.length) + after.orEmpty()).spaced()
        val n = minOf(left.length, innerBefore.length)
        val m = minOf(right.length, innerAfter.length)
        if (left.takeLast(n) == innerBefore.takeLast(n) && right.take(m) == innerAfter.take(m)) return true
        start = outer.indexOf(text, start + 1)
    }
    return false
}

/**
 * Este fragmento seguido de [next], si entre los dos solo hay espacios o puntuación: un resaltado que sigue en la
 * página siguiente (docs/10, N-19). Readium busca el texto con su contexto, así que basta con unir los textos; las
 * selecciones no traen selector CSS que lo limite a un elemento. null si no van seguidos. Hay que comprobar aparte que
 * el capítulo (href) sea el mismo.
 */
internal fun Locator.Text.joinedWith(next: Locator.Text): Locator.Text? {
    val after = this.after.orEmpty()
    val nextText = next.highlight.spaced().trim().ifEmpty { return null }
    val ownText = highlight.spaced().trim().ifEmpty { return null }
    // Lo de antes del otro acaba en este, salvo la puntuación del medio.
    val nextBefore = next.before.spaced().dropLastWhile { !it.isLetterOrDigit() }
    val ownEnd = ownText.dropLastWhile { !it.isLetterOrDigit() }
    val m = minOf(nextBefore.length, ownEnd.length)
    if (m == 0 || nextBefore.takeLast(m) != ownEnd.takeLast(m)) return null
    // Lo de después de este empieza por el otro tras un hueco corto sin letras ni números.
    val maxGap = after.indexOfFirst(Char::isLetterOrDigit).let { if (it < 0) after.length else it }
    val gap = (0..minOf(maxGap, MAX_GAP)).firstOrNull { k ->
        val following = after.drop(k).spaced()
        val n = minOf(following.length, nextText.length)
        n > 0 && following.take(n) == nextText.take(n)
    } ?: return null
    // Sin recortar el final propio: [after] empieza justo después, y un espacio final quitado pegaría las palabras
    // ("casay el"), un texto que Readium no encuentra en la página.
    val joined = highlight.orEmpty() + after.take(gap) + next.highlight.orEmpty().trimStart()
    return Locator.Text(before = before, highlight = joined, after = next.after)
}

private val LINE_BREAK = Regex("[ \\t]*\\n\\s*")

/** Caracteres entre dos fragmentos seguidos: espacios y puntuación, como "…\n\n  —". */
private const val MAX_GAP = 12

private fun String?.spaced() = orEmpty().replace(WHITESPACE, " ")

private val WHITESPACE = Regex("\\s+")
