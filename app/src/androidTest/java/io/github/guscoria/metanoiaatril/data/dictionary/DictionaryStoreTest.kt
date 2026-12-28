package io.github.guscoria.metanoiaatril.data.dictionary

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/** Con sus propias carpetas: no toca los datos del usuario. */
@RunWith(AndroidJUnit4::class)
class DictionaryStoreTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(target.cacheDir, "dictionary-test").apply { deleteRecursively(); mkdirs() }
    private val context = object : ContextWrapper(target) {
        override fun getFilesDir() = File(root, "files").apply { mkdirs() }
        override fun getCacheDir() = File(root, "cache").apply { mkdirs() }
        override fun getApplicationContext(): Context = this
    }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings = PreferenceDataStoreFactory.create(scope = scope) { File(root, "ajustes.preferences_pb") }
    private val store = DictionaryStore(context, settings, BookFiles(context))
    private val installed get() = File(context.filesDir, "dictionaries").list().orEmpty().toList()

    @After
    fun clean() {
        scope.cancel()
        root.deleteRecursively()
    }

    @Test
    fun instalaBuscaCambiaYElimina() = runBlocking {
        val draft = store.draft(dictionary(date = "2026-05-01"))
        assertEquals(listOf("Prueba", "en" to "es", 3), draft.run { listOf(name, languages, words) })
        store.install(draft, "en", "es")
        val first = store.dictionaries.first().single()
        assertEquals(listOf(first.id), installed)
        assertEquals(listOf("Prueba", "en", "es", 3, "Autora\nLicencia & más", true, false), first.run { listOf(name, from, to, words, about, active, missing) })
        assertTrue(File(context.cacheDir, "dictionary").list().orEmpty().isEmpty())
        // Las dos entradas de «Dog» y su plural llevan a su contenido.
        assertEquals(listOf("Dog: perro", "dog: can"), search(first, "«DOG,»"))
        assertEquals(listOf("Dog: perro"), search(first, "dogs"))
        assertEquals(emptyList<String>(), search(first, "perro"))

        store.install(store.draft(dictionary(date = "2026-11-26")), "en", "es")
        val second = store.dictionaries.first().single()
        assertEquals("2026-11-26", second.date)
        assertEquals(listOf(second.id), installed)

        store.delete(second.id)
        assertEquals(emptyList<Dictionary>(), store.dictionaries.first())
        assertEquals(emptyList<String>(), installed)
    }

    @Test
    fun loQueFallaOSeCancelaNoDejaNada() = runBlocking {
        val notIntact = mapOf(
            // Una entrada que apunta fuera del archivo, una palabra de menos y una forma sin palabra.
            dictionary(entrySize = 5000) to DictionaryProblem.DAMAGED,
            dictionary(count = 4) to DictionaryProblem.DAMAGED,
            dictionary(formOf = 9) to DictionaryProblem.DAMAGED,
        )
        notIntact.forEach { (uri, problem) ->
            try {
                store.install(store.draft(uri), "en", "es")
                fail("Se instaló")
            } catch (e: DictionaryException) {
                assertEquals(problem, e.problem)
            }
        }
        try {
            store.draft(Uri.fromFile(File(root, "no-existe.zip")))
            fail("Se leyó")
        } catch (e: DictionaryException) {
            assertEquals(DictionaryProblem.OTHER, e.problem)
        }
        try {
            store.install(store.draft(dictionary(words = 600)), "en", "es") { throw CancellationException() }
            fail("Se instaló")
        } catch (e: CancellationException) {
            assertEquals(emptyList<Dictionary>(), store.dictionaries.first())
        }
        assertEquals(emptyList<String>(), installed)
        assertTrue(File(context.cacheDir, "dictionary").list().orEmpty().isEmpty())
    }

    @Test
    fun elQuePierdeSuArchivoSeSenala() = runBlocking {
        store.install(store.draft(dictionary()), "en", "es")
        val dictionary = store.dictionaries.first().single()
        File(context.filesDir, "dictionaries/${dictionary.id}").delete()
        settings.edit { it[DictionaryStore.DICTIONARIES] = listOf(dictionary).toJson() + " " }
        assertTrue(store.dictionaries.first().single().missing)
        store.install(store.draft(dictionary()), "en", "es")
        assertEquals(listOf(false, true), store.dictionaries.first().single().run { listOf(missing, active) })
    }

    @Test
    fun unoDanadoNoSeUsaYSePideOtraVez() = runBlocking {
        store.install(store.draft(dictionary()), "en", "es")
        val dictionary = store.dictionaries.first().single()
        File(context.filesDir, "dictionaries/${dictionary.id}").writeText("esto no es una base de datos".repeat(100))
        assertNull(store.search(dictionary, "dog"))
        assertTrue(store.dictionaries.first().single().missing)
        // Y sin el archivo tampoco falla.
        assertNull(store.search(dictionary, "dog"))
    }

    @Test
    fun recuerdaElParDeCadaIdioma() = runBlocking {
        store.rememberPair("fr", "en-es")
        store.rememberPair("en", "en-fr")
        store.rememberPair("fr", "fr-es")
        assertEquals(mapOf("fr" to "fr-es", "en" to "en-fr"), store.lastPairs.first())
    }

    private suspend fun search(dictionary: Dictionary, text: String): List<String>? =
        store.search(dictionary, text)?.map { "${it.word}: ${it.parts.single().text}" }

    /** «Dog», «dog» y «cat», con «dogs» como forma de la primera; o [words] palabras inventadas. */
    private fun dictionary(date: String = "2026-11-26", entrySize: Int = 4, count: Int? = null, formOf: Int = 0, words: Int = 0): Uri {
        val entries = listOf("Dog" to "perro", "dog" to "can", "cat" to "gato") + List(words) { "w$it" to "x" }
        val dict = entries.joinToString("") { it.second }.toByteArray()
        var offset = 0
        val idx = data {
            entries.forEachIndexed { i, (word, body) ->
                writeWord(word)
                writeInt(offset)
                writeInt(if (i == 2) entrySize else body.length)
                offset += body.length
            }
        }
        val ifo = "StarDict's dict ifo file\nversion=3.0.0\nbookname=Prueba (en-es)\nwordcount=${count ?: entries.size}\nidxfilesize=${idx.size}\n" +
            "sametypesequence=m\ndate=$date\nauthor=Autora\ndescription=<p>Licencia &amp; más</p>\n"
        val file = File.createTempFile("dic", ".zip", root)
        ZipOutputStream(file.outputStream()).use { zip ->
            mapOf("p.ifo" to ifo.toByteArray(), "p.idx" to idx, "p.dict" to dict, "p.syn" to data { writeWord("dogs"); writeInt(formOf) }).forEach { (name, content) ->
                zip.putNextEntry(ZipEntry("prueba/$name"))
                zip.write(content)
            }
        }
        return Uri.fromFile(file)
    }

    private fun data(write: DataOutputStream.() -> Unit) = ByteArrayOutputStream().also { DataOutputStream(it).write() }.toByteArray()

    private fun DataOutputStream.writeWord(word: String) {
        write(word.toByteArray())
        write(0)
    }
}
