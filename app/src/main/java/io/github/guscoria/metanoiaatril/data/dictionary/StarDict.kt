package io.github.guscoria.metanoiaatril.data.dictionary

import java.io.ByteArrayOutputStream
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

    /** Lo que ocupará instalado, más o menos: las entradas tal cual y cada palabra dos veces, con su índice. */
    val installedSize get() = entries.length() + 3 * (File(dir, IDX).length() + File(dir, SYN).length())

    init {
        if (info["idxfilesize"]?.toLongOrNull() != File(dir, IDX).length()) throw DictionaryException(DictionaryProblem.DAMAGED)
    }

    /** Cada palabra, en orden, con la posición y el tamaño de su entrada. */
    fun forEachWord(action: (word: String, offset: Long, size: Int) -> Unit) {
        val wide = info["idxoffsetbits"] == "64"
        forEachRecord(File(dir, IDX)) { word, input ->
            action(word, if (wide) input.readLong() else input.readInt().toLong() and 0xFFFFFFFFL, input.readInt())
        }
    }

    /** Cada forma de `syn`, con el número de la palabra a la que lleva. */
    fun forEachSynonym(action: (form: String, word: Int) -> Unit) {
        val file = File(dir, SYN)
        if (file.exists()) forEachRecord(file) { form, input -> action(form, input.readInt()) }
    }

    /** Los registros de `idx` y `syn` empiezan igual: un texto que termina en un cero. */
    private fun forEachRecord(file: File, action: (String, DataInputStream) -> Unit) = DataInputStream(file.inputStream().buffered()).use { input ->
        val text = ByteArrayOutputStream()
        while (true) {
            var byte = input.read()
            if (byte < 0) break
            while (byte > 0) {
                text.write(byte)
                if (text.size() > MAX_WORD_BYTES) throw DictionaryException(DictionaryProblem.DAMAGED)
                byte = input.read()
            }
            if (byte < 0) throw EOFException()
            action(text.toByteArray().decodeToString(), input)
            text.reset()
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
                    val buffer = ByteArray(64 * 1024)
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

/** Los idiomas entre los que se puede elegir: los de dos letras de la norma ISO 639. */
val LANGUAGE_CODES: List<String> = Locale.getISOLanguages().filter { it.length == 2 }

/** El par de idiomas escrito en uno de [names] («en-es», «eng-spa»), con códigos de dos letras; null si no está (D-2). */
internal fun languagePair(vararg names: String?): Pair<String, String>? =
    names.filterNotNull().flatMap { LANGUAGE_PAIR.findAll(it.lowercase(Locale.ROOT)) }.firstNotNullOfOrNull { match ->
        val (from, to) = match.destructured.toList().map { TWO_LETTERS[it] }
        if (from != null && to != null) from to to else null
    }
