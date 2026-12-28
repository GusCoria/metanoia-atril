package io.github.guscoria.metanoiaatril.data.dictionary

import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.MissingResourceException
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/** Por qué no se pudo instalar un diccionario (docs/13, D-1). */
enum class DictionaryProblem { NOT_ZIP, NOT_STARDICT, SEVERAL, DAMAGED, NO_SPACE, OTHER }

class DictionaryException(val problem: DictionaryProblem, cause: Throwable? = null) : IOException(problem.name, cause)

/**
 * Un diccionario StarDict ya extraído en una carpeta (https://stardict-4.sourceforge.net/StarDictFileFormat): `ifo`, su
 * ficha; `idx`, las palabras y dónde está la entrada de cada una dentro de `dict`; y `syn`, opcional, otras formas de esas
 * palabras.
 */
internal class StarDict private constructor(private val dir: File) {
    private val info = readInfo()

    /** Con el par de idiomas, si lo trae: «English-español FreeDict+WikDict dictionary (en-es)». */
    val name = info.getValue("bookname")
    val wordCount = info["wordcount"]?.toIntOrNull() ?: throw DictionaryException(DictionaryProblem.DAMAGED)
    val date = info["date"].orEmpty()
    val author = info["author"].orEmpty()

    /** En HTML. */
    val description = info["description"].orEmpty()

    /** De qué tipo es cada parte de una entrada; vacío si lo dice cada entrada. */
    val types = info["sametypesequence"].orEmpty()
    val entries = File(dir, DICT)

    /** Lo que ocupará instalado, más o menos: las entradas comprimidas, dónde está cada una y el índice. Medido con los de reader.dict. */
    val installedSize get() = entries.length() * 3 / 10 + wordCount * 25L + (File(dir, IDX).length() + File(dir, SYN).length()) * 14 / 10

    init {
        if (info["idxfilesize"]?.toLongOrNull() != File(dir, IDX).length()) throw DictionaryException(DictionaryProblem.DAMAGED)
    }

    /**
     * Cada palabra, con la posición y el tamaño de su entrada, y cada forma de `syn`, con el número de la palabra a la que
     * lleva. Los dos archivos vienen ordenados: se leen a la vez para que las claves salgan en orden, que es como el índice se
     * escribe deprisa.
     */
    fun forEachKey(onWord: (key: String, word: String, offset: Long, size: Int) -> Unit, onForm: (key: String, word: Int) -> Unit) {
        val wide = info["idxoffsetbits"] == "64"
        val syn = File(dir, SYN).takeIf { it.exists() }
        Records(File(dir, IDX).inputStream()).use { words ->
            Records(syn?.inputStream() ?: ByteArrayInputStream(ByteArray(0))).use { forms ->
                while (true) {
                    val word = words.key
                    val form = forms.key
                    if (word != null && (form == null || word <= form)) {
                        onWord(word, words.text, words.input.run { if (wide) readLong() else readInt().toLong() and 0xFFFFFFFFL }, words.input.readInt())
                        words.next()
                    } else {
                        onForm(form ?: break, forms.input.readInt())
                        forms.next()
                    }
                }
            }
        }
    }

    /** Los registros de `idx` y `syn` empiezan igual: un texto que termina en un cero. Lo que sigue se lee de [input]. */
    private class Records(file: InputStream) : Closeable by file {
        val input = DataInputStream(file.buffered(BUFFER_BYTES))
        var text = ""
            private set

        /** null al terminar. */
        var key: String? = null
            private set
        private val bytes = ByteArray(MAX_WORD_BYTES)

        init {
            next()
        }

        fun next() {
            var size = 0
            while (true) {
                val byte = input.read()
                if (byte == 0) break
                if (byte < 0) {
                    if (size > 0) throw EOFException()
                    key = null
                    return
                }
                if (size == bytes.size) throw DictionaryException(DictionaryProblem.DAMAGED)
                bytes[size++] = byte.toByte()
            }
            text = bytes.decodeToString(0, size)
            key = dictionaryKey(text)
        }
    }

    private fun readInfo(): Map<String, String> {
        val file = File(dir, IFO)
        if (file.length() > MAX_INFO_BYTES) throw DictionaryException(DictionaryProblem.DAMAGED)
        val lines = file.readText().removePrefix("\uFEFF").lines()
        if (lines.first().trim() != "StarDict's dict ifo file") throw DictionaryException(DictionaryProblem.NOT_STARDICT)
        val info = lines.drop(1).filter { '=' in it }.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
        if (info["bookname"].isNullOrBlank()) throw DictionaryException(DictionaryProblem.DAMAGED)
        return info
    }

    companion object {
        private const val IFO = "ifo"
        private const val IDX = "idx"
        private const val DICT = "dict"
        private const val SYN = "syn"
        private const val ZIP_HEADER = 0x504B0304

        // El formato pide menos de 256 bytes por palabra; se deja margen.
        private const val MAX_WORD_BYTES = 1024
        private const val MAX_INFO_BYTES = 1024 * 1024L
        private const val BUFFER_BYTES = 64 * 1024

        /**
         * Saca de un ZIP los archivos de un diccionario y los deja en [dir], con nombres fijos: los del ZIP no se usan como
         * ruta. [checkpoint] se llama a cada trozo y puede lanzar una excepción para dejarlo.
         */
        fun unpack(zip: InputStream, dir: File, checkpoint: () -> Unit = {}): StarDict {
            val source = zip.buffered()
            source.mark(Int.SIZE_BYTES)
            val header = try {
                DataInputStream(source).readInt()
            } catch (e: EOFException) {
                null
            }
            if (header != ZIP_HEADER) throw DictionaryException(DictionaryProblem.NOT_ZIP)
            source.reset()
            // Latin-1 nunca falla con un nombre mal codificado, y solo hace falta el final, que es ASCII.
            val content = ZipInputStream(source, Charsets.ISO_8859_1)
            while (true) {
                val entry = content.nextEntry ?: break
                val name = entry.name.substringAfterLast('/').lowercase(Locale.ROOT)
                val plain = name.removeSuffix(".gz").removeSuffix(".dz")
                val part = plain.substringAfterLast('.', "").takeIf { it in setOf(IFO, IDX, DICT, SYN) }
                // macOS añade un «._nombre» por cada archivo.
                if (entry.isDirectory || part == null || name.startsWith("._")) continue
                val target = File(dir, part)
                if (target.exists()) throw DictionaryException(DictionaryProblem.SEVERAL)
                val data = if (plain == name) content else GZIPInputStream(content)
                target.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        val read = data.read(buffer)
                        if (read < 0) break
                        checkpoint()
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (listOf(IFO, IDX, DICT).any { !File(dir, it).exists() }) throw DictionaryException(DictionaryProblem.NOT_STARDICT)
            return StarDict(dir)
        }
    }
}

/** El segundo idioma se mira sin consumirlo: en «big-en-es» el par es el de detrás. */
private val LANGUAGE_PAIR = Regex("(?<!\\p{L})([a-z]{2,3})-(?=([a-z]{2,3})(?!\\p{L}))")

/** «en» y «eng» → «en». */
private val TWO_LETTERS: Map<String, String> by lazy {
    buildMap {
        LANGUAGE_CODES.forEach { code ->
            put(code, code)
            try {
                put(Locale.forLanguageTag(code).isO3Language, code)
            } catch (e: MissingResourceException) {
                // Android no tiene el de tres letras: vale el de dos.
            }
        }
    }
}

/** El código de dos letras de [code], que en un EPUB puede venir con tres («spa»); tal cual si no se conoce. */
internal fun languageCode(code: String): String = code.lowercase(Locale.ROOT).let { TWO_LETTERS[it] ?: it }

/** Los idiomas entre los que se puede elegir: los de dos letras de la norma ISO 639. */
val LANGUAGE_CODES: List<String> = Locale.getISOLanguages().filter { it.length == 2 }

/** El par de idiomas escrito en uno de [names] («en-es», «eng-spa»), con códigos de dos letras; null si no está (D-2). */
internal fun languagePair(vararg names: String?): Pair<String, String>? =
    names.filterNotNull().flatMap { LANGUAGE_PAIR.findAll(it.lowercase(Locale.ROOT)) }.firstNotNullOfOrNull { match ->
        val (from, to) = match.destructured.toList().map { TWO_LETTERS[it] }
        if (from != null && to != null) from to to else null
    }
