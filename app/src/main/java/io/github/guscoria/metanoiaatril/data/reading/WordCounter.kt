package io.github.guscoria.metanoiaatril.data.reading

import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.epub.EpubOpenResult
import io.github.guscoria.metanoiaatril.epub.EpubOpener
import java.io.File
import java.io.IOException
import java.text.BreakIterator
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import org.jsoup.parser.TagSet
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.getOrElse

/** Palabras por página de cada libro ya contado, por su huella. [complete]: no falta ninguno por contar. */
data class BookWords(val perPage: Map<String, Double> = emptyMap(), val complete: Boolean = false)

/**
 * Cuenta las palabras de un libro para el ritmo de lectura (docs/15, ES-16). Se hace en el teléfono y una sola vez: el
 * resultado se guarda en un archivo de la app, sin el texto. No va en las copias de seguridad: se vuelve a contar.
 */
@Singleton
class WordCounter @Inject constructor(@ApplicationContext context: Context, private val opener: EpubOpener) {
    private val file = File(context.noBackupFilesDir, "words-per-page")
    private val counting = Mutex()
    private var known: MutableMap<String, Double>? = null

    /** Palabras por página, de media, con las páginas del pie del lector; null si el libro no se puede leer. */
    suspend fun perPage(book: BookEntity): Double? = withContext(Dispatchers.IO) {
        counting.withLock {
            val counted = known ?: load().also { known = it }
            counted[book.contentHash] ?: if (book.hasFile) count(book)?.also { save(counted, book.contentHash, it) } else null
        }
    }

    private suspend fun count(book: BookEntity): Double? {
        val publication = (opener.open(book.fileUri.toUri()) as? EpubOpenResult.Success)?.publication ?: return null
        return try {
            var words = 0
            for (link in publication.readingOrder) {
                currentCoroutineContext().ensureActive()
                val chapter = publication.get(link) ?: continue
                // Un capítulo que hoy no se puede leer: mejor sin cuenta que guardar una falsa.
                val html = try {
                    chapter.read().getOrElse { return null }
                } finally {
                    chapter.close()
                }
                words += countWords(html)
            }
            val pages = publication.positions().size
            if (words > 0 && pages > 0) words.toDouble() / pages else null
        } finally {
            publication.close()
        }
    }

    private fun load(): MutableMap<String, Double> {
        val lines = if (file.exists()) file.readLines() else emptyList()
        return lines.mapNotNull { line -> line.substringAfter(' ').toDoubleOrNull()?.let { line.substringBefore(' ') to it } }.toMap(mutableMapOf())
    }

    private fun save(counted: MutableMap<String, Double>, hash: String, words: Double) {
        counted[hash] = words
        try {
            file.appendText("$hash $words\n")
        } catch (e: IOException) {
            // Solo se pierde el ahorro: se contará otra vez al volver a abrir la app.
            Log.w("WordCounter", "No se guardó la cuenta de palabras", e)
        }
    }
}

/** Las palabras de un capítulo. Vale también para idiomas que no las separan con espacios. */
internal fun countWords(html: ByteArray): Int {
    // Como XML: en HTML, un <title/> vacío se tragaría el capítulo. Las etiquetas de HTML separan los párrafos.
    val text = Jsoup.parse(html.inputStream(), null, "", Parser.xmlParser().tagSet(TagSet.Html())).select("body").text()
    val breaks = BreakIterator.getWordInstance(Locale.ROOT).apply { setText(text) }
    var words = 0
    var start = breaks.first()
    var end = breaks.next()
    while (end != BreakIterator.DONE) {
        if (Character.isLetterOrDigit(text.codePointAt(start))) words++
        start = end
        end = breaks.next()
    }
    return words
}
