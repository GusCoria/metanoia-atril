package io.github.guscoria.metanoiaatril.data.dictionary

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StarDictTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dict = "perro, canperrera".toByteArray()
    private val idx = data {
        writeWord("dog"); writeInt(0); writeInt(10)
        writeWord("ñandú"); writeInt(10); writeInt(7)
    }
    private val syn = data { writeWord("Dogs"); writeInt(0); writeWord("ñandúes"); writeInt(1) }

    private fun info(words: Int = 2, size: Int = idx.size) =
        "StarDict's dict ifo file\nversion=3.0.0\nbookname=Prueba (en-es)\nwordcount=$words\nidxfilesize=$size\nsametypesequence=m\ndate=2026-11-26\n".toByteArray()

    @Test
    fun `lee las palabras, las formas y la ficha`() {
        val source = unpack("a/x.ifo" to info(), "a/x.idx" to idx, "a/x.dict" to dict, "a/x.syn" to syn, "a/leeme.txt" to dict)
        // En el orden de las claves, aunque vengan de dos archivos.
        assertEquals(listOf("dog dog 0 10", "dogs > 0", "ñandú ñandú 10 7", "ñandúes > 1"), source.keys())
        assertEquals(listOf("Prueba (en-es)", 2, "2026-11-26", "m"), source.run { listOf(name, wordCount, date, types) })
    }

    @Test
    fun `abre los comprimidos y las posiciones de 64 bits`() {
        val wide = data { writeWord("dog"); writeLong(0); writeInt(10) }
        val ifo = info(words = 1, size = wide.size) + "idxoffsetbits=64\n".toByteArray()
        val source = unpack("x.ifo" to ifo, "x.idx.gz" to gzip(wide), "x.dict.dz" to gzip(dict))
        assertEquals(listOf("dog dog 0 10"), source.keys())
        assertEquals(dict.toList(), source.entries.readBytes().toList())
    }

    @Test
    fun `dice por que no sirve un archivo`() {
        assertProblem(DictionaryProblem.NOT_ZIP) { StarDict.unpack("no es un ZIP".byteInputStream(), folder.newFolder()) }
        assertProblem(DictionaryProblem.NOT_ZIP) { StarDict.unpack("".byteInputStream(), folder.newFolder()) }
        assertProblem(DictionaryProblem.NOT_STARDICT) { unpack("libro.txt" to dict) }
        assertProblem(DictionaryProblem.NOT_STARDICT) { unpack("x.ifo" to info(), "x.idx" to idx) }
        assertProblem(DictionaryProblem.NOT_STARDICT) { unpack("x.ifo" to dict, "x.idx" to idx, "x.dict" to dict) }
        assertProblem(DictionaryProblem.SEVERAL) { unpack("a.ifo" to info(), "b.ifo" to info()) }
        assertProblem(DictionaryProblem.DAMAGED) { unpack("x.ifo" to info(size = 3), "x.idx" to idx, "x.dict" to dict) }
        val endless = ByteArray(5000) { 'a'.code.toByte() }
        assertProblem(DictionaryProblem.DAMAGED) { unpack("x.ifo" to info(size = 5000), "x.idx" to endless, "x.dict" to dict).keys() }
        assertThrows(EOFException::class.java) { unpack("x.ifo" to info(), "x.idx" to idx, "x.dict" to dict, "x.syn" to "dogs".toByteArray()).keys() }
    }

    @Test
    fun `los nombres del ZIP no se usan como ruta`() {
        val dir = folder.newFolder("dentro")
        StarDict.unpack(zip("../../fuera.ifo" to info(), "/x.idx" to idx, "..\\x.dict" to dict).inputStream(), dir)
        assertEquals(setOf("ifo", "idx", "dict"), dir.list().orEmpty().toSet())
        assertEquals(listOf("dentro"), folder.root.list().orEmpty().toList())
    }

    @Test
    fun `encuentra los idiomas en el nombre`() {
        assertEquals("en" to "es", languagePair("English-español FreeDict+WikDict dictionary (en-es)", null))
        assertEquals("en" to "es", languagePair("Diccionario", "wikdict-en-es.zip"))
        assertEquals("en" to "es", languagePair("freedict-eng-spa-0.3.zip"))
        assertEquals("en" to "es", languagePair("big-en-es"))
        assertNull(languagePair("Diccionario español-inglés", "mi-diccionario.zip"))
        assertEquals("es" to "es", languagePair("reader.dict ES", "dict-es-es-noetym (1).zip"))
        assertNull(languagePair(null))
        assertEquals(listOf("es", "es", "xx"), listOf("spa", "ES", "xx").map(::languageCode))
    }

    @Test
    fun `una palabra se busca sin importar mayusculas ni el tipo de apostrofo`() {
        assertEquals("don't", dictionaryKey("Don’t"))
        assertEquals("give up", dictionaryKey(" Give\n up "))
        assertEquals("canción", dictionaryKey("Can\u00ADcio\u0301n"))
    }

    private fun StarDict.keys() = buildList {
        forEachKey({ key, word, offset, size -> add("$key $word $offset $size") }, { key, word -> add("$key > $word") })
    }

    private fun assertProblem(problem: DictionaryProblem, action: () -> Unit) =
        assertEquals(problem, assertThrows(DictionaryException::class.java, action).problem)

    private fun unpack(vararg files: Pair<String, ByteArray>) = StarDict.unpack(zip(*files).inputStream(), folder.newFolder())

    private fun zip(vararg files: Pair<String, ByteArray>) = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            files.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
            }
        }
    }.toByteArray()

    private fun gzip(content: ByteArray) = ByteArrayOutputStream().also { bytes -> GZIPOutputStream(bytes).use { it.write(content) } }.toByteArray()

    private fun data(write: DataOutputStream.() -> Unit) = ByteArrayOutputStream().also { DataOutputStream(it).write() }.toByteArray()

    private fun DataOutputStream.writeWord(word: String) {
        write(word.toByteArray())
        write(0)
    }
}
