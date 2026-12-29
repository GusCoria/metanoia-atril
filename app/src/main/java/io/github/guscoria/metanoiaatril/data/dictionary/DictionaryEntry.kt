package io.github.guscoria.metanoiaatril.data.dictionary

import android.database.sqlite.SQLiteDatabase
import java.io.IOException
import java.util.zip.InflaterInputStream

/** Una entrada tal como viene en el diccionario. */
data class DictionaryEntry(val word: String, val parts: List<EntryPart>)

/** [type]: la letra de StarDict que dice cómo está escrito [text] (`h`, HTML; `m`, texto solo…). */
data class EntryPart(val type: Char, val text: String)

/** Más entradas para una palabra no las tiene un diccionario real: así uno mal hecho no llena la memoria. */
private const val MAX_ENTRIES = 100

/**
 * Las entradas de [text]; ninguna si no está. Primero la palabra tal como está en el libro y después aquellas de las que es
 * una forma (docs/13, D-16): en «left», «left» y luego «leave».
 */
internal fun SQLiteDatabase.search(text: String): List<DictionaryEntry> {
    val types = rawQuery("SELECT types FROM format", null).use { if (it.moveToFirst()) it.getString(0) else "" }
    return searchKeys(text).firstNotNullOfOrNull { key ->
        val query = "SELECT word, start, size, body FROM words JOIN entries ON entries.id = entry JOIN blocks ON blocks.id = block " +
            "WHERE key = ? ORDER BY entry LIMIT $MAX_ENTRIES"
        rawQuery(query, arrayOf(key)).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(DictionaryEntry(cursor.getString(0), entryParts(entryBody(cursor.getBlob(3), cursor.getInt(1), cursor.getInt(2)), types)))
            }
        }.ifEmpty { null }
    }.orEmpty().closestFirst(text)
}

/** Lo que ocupa una entrada dentro de su bloque comprimido. */
private fun entryBody(block: ByteArray, start: Int, size: Int): ByteArray {
    val bytes = InflaterInputStream(block.inputStream()).use { it.readBytes() }
    if (start < 0 || size < 0 || start + size > bytes.size) throw IOException("Entrada fuera de su bloque")
    return bytes.copyOfRange(start, start + size)
}

/**
 * Lo que en el libro no es va al final: con «children», «child» antes que el apellido «Children»; con «No» al empezar una
 * frase, «no» antes que las siglas «NO».
 */
internal fun List<DictionaryEntry>.closestFirst(text: String): List<DictionaryEntry> {
    val keys = searchKeys(text)
    val capital = text.isCapitalized()
    val acronym = text.isAcronym()
    return sortedWith(
        compareBy({ !acronym && it.word.isAcronym() }, { !capital && it.word.isCapitalized() }, { dictionaryKey(it.word) !in keys }),
    )
}

private fun String.isCapitalized() = firstOrNull { it.isLetter() }?.isUpperCase() == true

/** Una letra sola no lo es: «I» y «A» son palabras. */
private fun String.isAcronym() = filter { it.isLetter() }.let { it.length > 1 && it.all(Char::isUpperCase) }

/** Tal cual y, si no está, sin los signos de alrededor: «peeped,» → «peeped». */
internal fun searchKeys(text: String): List<String> =
    dictionaryKey(text).let { listOf(it, it.trim { char -> !char.isLetterOrDigit() }) }.filter { it.isNotEmpty() }.distinct()

/** Cuántas palabras hay en [text]; los signos sueltos no cuentan. */
internal fun wordCount(text: String): Int = text.split(Regex("\\s+")).count { word -> word.any { it.isLetterOrDigit() } }

/**
 * Las partes de una entrada. [types] dice el tipo de cada una, o está vacío y lo dice la primera letra de cada parte. Los
 * tipos en minúscula son textos que terminan en un cero; los que van en mayúscula, archivos con su tamaño delante. Con
 * [types], a la última parte le falta ese cero o ese tamaño: llega hasta el final.
 */
internal fun entryParts(body: ByteArray, types: String): List<EntryPart> = buildList {
    var at = 0
    var part = 0
    while (at < body.size && (types.isEmpty() || part < types.length)) {
        val type = if (types.isEmpty()) body[at++].toInt().toChar() else types[part]
        val last = types.isNotEmpty() && part == types.length - 1
        part++
        if (type.isUpperCase()) {
            if (last || body.size - at < Int.SIZE_BYTES) break
            val size = body.copyOfRange(at, at + Int.SIZE_BYTES).fold(0) { sum, byte -> (sum shl 8) or (byte.toInt() and 0xFF) }
            if (size < 0 || size > body.size - at - Int.SIZE_BYTES) break
            at += Int.SIZE_BYTES + size
        } else {
            val zero = if (last) -1 else (at until body.size).firstOrNull { body[it] == 0.toByte() } ?: -1
            val end = if (zero < 0) body.size else zero
            add(EntryPart(type, body.decodeToString(at, end)))
            at = end + 1
        }
    }
}
