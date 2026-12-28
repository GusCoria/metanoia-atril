package io.github.guscoria.metanoiaatril.data.dictionary

import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteDatabase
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
        assertEquals(listOf("Prueba", "en" to "en", 4), draft.run { listOf(name, languages, words) })
        store.install(draft, "en")
        val first = store.dictionaries.first().single()
        assertEquals(listOf(first.id), installed)
        assertEquals(listOf("Prueba", "en", "en", 4, "Autora\nLicencia & más", true, false), first.run { listOf(name, from, to, words, about, active, missing) })
        assertTrue(File(context.cacheDir, "dictionary").list().orEmpty().isEmpty())
        // Las dos entradas de «Dog» y su plural llevan a su contenido, primero la que está escrita igual.
        assertEquals(listOf("Dog: perro", "dog: can"), search(first, "«DOG,»"))
        assertEquals(listOf("dog: can", "Dog: perro"), search(first, "dog"))
        assertEquals(listOf("Dog: perro"), search(first, "dogs"))
        assertEquals(emptyList<String>(), search(first, "perro"))

        store.install(store.draft(dictionary(date = "2026-11-26")), "en")
        val second = store.dictionaries.first().single()
        assertEquals("2026-11-26", second.date)
        assertEquals(listOf(second.id), installed)

        store.delete(setOf(second.id))
        assertEquals(emptyList<Dictionary>(), store.dictionaries.first())
        assertEquals(emptyList<String>(), installed)
    }

    @Test
    fun loQueFallaOSeCancelaNoDejaNada() = runBlocking {
        val notIntact = mapOf(
            // Una entrada que apunta fuera del archivo, una palabra de menos y una forma sin palabra.
            dictionary(entrySize = 5000) to DictionaryProblem.DAMAGED,
            dictionary(count = 5) to DictionaryProblem.DAMAGED,
            dictionary(formOf = 9) to DictionaryProblem.DAMAGED,
        )
        notIntact.forEach { (uri, problem) ->
            try {
                store.install(store.draft(uri), "en")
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
            store.install(store.draft(dictionary(words = 600)), "en") { throw CancellationException() }
            fail("Se instaló")
        } catch (e: CancellationException) {
            assertEquals(emptyList<Dictionary>(), store.dictionaries.first())
        }
        assertEquals(emptyList<String>(), installed)
        assertTrue(File(context.cacheDir, "dictionary").list().orEmpty().isEmpty())
    }

    @Test
    fun elQuePierdeSuArchivoSeSenala() = runBlocking {
        store.install(store.draft(dictionary()), "en")
        val dictionary = store.dictionaries.first().single()
        File(context.filesDir, "dictionaries/${dictionary.id}").delete()
        settings.edit { it[DictionaryStore.DICTIONARIES] = listOf(dictionary).toJson() + " " }
        assertTrue(store.dictionaries.first().single().missing)
        store.install(store.draft(dictionary()), "en")
        assertEquals(listOf(false, true), store.dictionaries.first().single().run { listOf(missing, active) })
    }

    @Test
    fun unoDanadoNoSeUsaYSePideOtraVez() = runBlocking {
        store.install(store.draft(dictionary()), "en")
        val dictionary = store.dictionaries.first().single()
        val file = File(context.filesDir, "dictionaries/${dictionary.id}")
        // Uno instalado con la 0.3.45, con las entradas sin comprimir, no se borra: se puede cambiar por el mismo.
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("DROP TABLE entries")
            it.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY, word TEXT NOT NULL, body BLOB NOT NULL)")
        }
        assertNull(store.search(dictionary, "dog"))
        assertEquals(listOf(dictionary), store.dictionaries.first())
        file.writeText("esto no es una base de datos".repeat(100))
        assertNull(store.search(dictionary, "dog"))
        assertTrue(store.dictionaries.first().single().missing)
        // Y sin el archivo tampoco falla.
        assertNull(store.search(dictionary, "dog"))
    }

    @Test
    fun cadaEntradaSaleDeSuBloque() = runBlocking {
        // Más de lo que cabe en un bloque.
        store.install(store.draft(dictionary(words = 20_000)), "en")
        val dictionary = store.dictionaries.first().single()
        listOf(0, 9_999, 19_999).forEach { assertEquals(listOf("w$it: x$it"), search(dictionary, "w$it")) }
        assertEquals(listOf("cat: gato"), search(dictionary, "cat"))
    }

    @Test
    fun ofreceUnaPalabraOUnaExpresionQueEste() = runBlocking {
        // Sin diccionario: con una palabra se ofrece instalarlo; con una expresión no se sabe si está.
        assertEquals(listOf(true, false), listOf("dog", "cat out of the bag").map { store.offers(it) })
        store.install(store.draft(dictionary()), "en")
        val texts = listOf("dog", "nada", "Cat  out\nof the bag,", "the cat", "the cat out of the bag", "…", "")
        assertEquals(listOf(true, true, true, false, false, false, false), texts.map { store.offers(it) })
    }

    @Test
    fun recuerdaElIdiomaDeCadaLibro() = runBlocking {
        store.chooseLanguage("h1", "es")
        store.chooseLanguage("h2", "en")
        store.chooseLanguage("h1", "fr")
        assertEquals(mapOf("h1" to "fr", "h2" to "en"), store.bookLanguages.first())
    }

    private suspend fun search(dictionary: Dictionary, text: String): List<String>? =
        store.search(dictionary, text)?.map { "${it.word}: ${it.parts.single().text}" }

    /** «Dog», «dog», «cat» y «cat out of the bag», con «dogs» como forma de la primera; o [words] palabras inventadas. */
    private fun dictionary(date: String = "2026-11-26", entrySize: Int = 4, count: Int? = null, formOf: Int = 0, words: Int = 0): Uri {
        val entries = listOf("Dog" to "perro", "dog" to "can", "cat" to "gato", "cat out of the bag" to "varias") + List(words) { "w$it" to "x$it" }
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
        val ifo = "StarDict's dict ifo file\nversion=3.0.0\nbookname=Prueba (en-en)\nwordcount=${count ?: entries.size}\nidxfilesize=${idx.size}\n" +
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
