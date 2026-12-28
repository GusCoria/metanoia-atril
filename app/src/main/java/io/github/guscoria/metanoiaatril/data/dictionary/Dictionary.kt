package io.github.guscoria.metanoiaatril.data.dictionary

import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Un diccionario instalado. [from] y [to] son códigos de idioma: iguales, si da definiciones; distintos, si traduce, y
 * entonces ya no se consulta (docs/13, D-13). [active]: el que se usa en su idioma (D-9). [missing]: está en la lista, pero no
 * su archivo; llegó con una copia de seguridad (D-7).
 */
data class Dictionary(
    val id: String,
    val name: String,
    val from: String,
    val to: String,
    val date: String,
    val words: Int,
    val size: Long,
    val about: String,
    val active: Boolean = false,
    val missing: Boolean = false,
) {
    /** Otra versión del mismo: instalarla lo cambia. */
    fun isSameAs(name: String, from: String, to: String) = this.name == name && this.from == from && this.to == to

    fun sharesPairWith(other: Dictionary) = pair == other.pair

    val givesDefinitions get() = from == to

    private val pair get() = from to to
}

/** En cada idioma se usa uno de los que tienen archivo: el elegido o, si no hay, el último que se instaló (D-9). */
internal fun List<Dictionary>.oneActivePerPair(): List<Dictionary> {
    val active = filter { !it.missing }.groupBy { it.from to it.to }.values.map { pair -> pair.firstOrNull { it.active } ?: pair.last() }.toSet()
    // Uno sin archivo conserva su marca: al instalarlo otra vez vuelve a ser el que se usa.
    return map { if (it.missing) it else it.copy(active = it in active) }
}

internal fun List<Dictionary>.choosing(id: String): List<Dictionary> {
    val chosen = firstOrNull { it.id == id } ?: return this
    return map { if (it.sharesPairWith(chosen)) it.copy(active = it.id == id) else it }
}

/** Con [new] al final, en lugar de su versión anterior si la había. Solo pasa a usarse si se usaba esa o no hay otro en su idioma. */
internal fun List<Dictionary>.installing(new: Dictionary): List<Dictionary> {
    val (old, rest) = partition { it.isSameAs(new.name, new.from, new.to) }
    val list = rest + new
    return (if (old.any { it.active }) list.choosing(new.id) else list).oneActivePerPair()
}

/** Los que se pueden consultar: el de definiciones que se usa en cada idioma. */
internal fun List<Dictionary>.inUse(): List<Dictionary> = filter { it.givesDefinitions && it.active && !it.missing }

/** Con los de [others] que no estén ya. En los idiomas que ya hay aquí, se sigue usando el de aquí. */
internal fun List<Dictionary>.union(others: List<Dictionary>): List<Dictionary> = this + others
    .filter { other -> none { it.id == other.id || it.isSameAs(other.name, other.from, other.to) } }
    .map { other -> if (any(other::sharesPairWith)) other.copy(active = false) else other }

internal fun List<Dictionary>.toJson(): String = JSONArray(
    map {
        JSONObject()
            .put("id", it.id).put("name", it.name).put("from", it.from).put("to", it.to).put("date", it.date)
            .put("words", it.words).put("size", it.size).put("about", it.about).put("active", it.active)
    },
).toString()

/** Lo contrario de [toJson]. Puede venir de una copia de seguridad: con un identificador que no sea de Atril, lanza JSONException. */
internal fun dictionariesOf(json: String?): List<Dictionary> {
    val list = JSONArray(json ?: return emptyList())
    return List(list.length()) { i ->
        list.getJSONObject(i).run {
            Dictionary(
                id = getString("id").also { if (!isId(it)) throw JSONException("Identificador no válido") },
                name = getString("name"),
                from = getString("from"),
                to = getString("to"),
                date = getString("date"),
                words = getInt("words"),
                size = getLong("size"),
                about = getString("about"),
                active = getBoolean("active"),
            )
        }
    }
}

/** Es el nombre de su archivo: no puede ser una ruta. */
private fun isId(text: String) = try {
    UUID.fromString(text).toString() == text
} catch (e: IllegalArgumentException) {
    false
}

private val SPACES = Regex("\\s+")

/** Cómo se guarda y se busca una palabra: sin mayúsculas, con el mismo apóstrofo y sin guiones de división. Los acentos cuentan. */
internal fun dictionaryKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC).replace("\u00AD", "").replace('’', '\'').lowercase(Locale.ROOT).trim()
        // Al instalar pasan por aquí millones de palabras, y casi ninguna tiene espacios.
        .let { if (it.any(Char::isWhitespace)) it.replace(SPACES, " ") else it }
