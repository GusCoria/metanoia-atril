package io.github.guscoria.metanoiaatril.ui.reader

import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.services.search.SearchService
import org.readium.r2.shared.publication.services.search.StringSearchService

/** Lo que Atril espera del buscador de Readium con «Palabra completa»; usa el de Android, distinto en cada versión. */
@OptIn(ExperimentalReadiumApi::class)
class WholeWordSearchTest {
    private fun find(query: String, text: String, wholeWord: Boolean): List<String> = runBlocking {
        StringSearchService.IcuAlgorithm()
            .findRanges(query, SearchService.Options(wholeWord = wholeWord), text, Locale("es"))
            // Con lo que la rodea, para ver cuál es.
            .map { text.substring((it.first - 1).coerceAtLeast(0), (it.last + 2).coerceAtMost(text.length)) }
    }

    @Test
    fun soloEncuentraLaPalabraSuelta() {
        val text = "He dicho que hecho está. De noche no lo he visto; —he aquí— «he», ¿he? Hemos, eché."
        assertEquals(listOf("He ", " he ", "—he ", "«he»", "¿he?"), find("he", text, wholeWord = true))
        assertEquals(9, find("he", text, wholeWord = false).size)
    }

    @Test
    fun losAcentosYLaEnieSonLetras() {
        assertEquals(listOf(" si ", " sí,"), find("si", "No si así, sí, siño.", wholeWord = true))
        assertEquals(listOf(" ano "), find("ano", "El año, un ano y bañano.", wholeWord = true))
        // Un guion oculto no parte la palabra.
        assertEquals(emptyList<String>(), find("he", "he\u00adcho", wholeWord = true))
    }

    @Test
    fun unApostrofoNoSeparaPalabras() {
        // Límite conocido (docs/14, etapa 1).
        assertEquals(listOf("he "), find("he", "he is, he's, he’s", wholeWord = true))
    }

    @Test
    fun unaFraseEmpiezaYAcabaEnPalabras() {
        assertEquals(listOf(" he visto."), find("he visto", "Noche visto y he vistoso, he visto.", wholeWord = true))
    }
}
