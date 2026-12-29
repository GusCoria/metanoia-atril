package io.github.guscoria.metanoiaatril.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSearchTest {
    @Test
    fun `la pagina de un resultado es la que diria el pie`() {
        val pages = listOf(10, 11, 12)
        assertEquals(10, hitPage(0.0, pages))
        assertEquals(11, hitPage(0.3, pages))
        assertEquals(12, hitPage(0.51, pages))
        assertEquals(12, hitPage(1.0, pages))
        assertEquals(7, hitPage(0.9, listOf(7)))
        assertEquals(null, hitPage(0.5, emptyList()))
    }

    @Test
    fun `una sola letra solo se busca como palabra completa`() {
        assertTrue(tooShortToSearch("a", wholeWord = false))
        assertFalse(tooShortToSearch("a", wholeWord = true))
        assertFalse(tooShortToSearch("he", wholeWord = false))
        assertTrue(tooShortToSearch("", wholeWord = true))
    }

    @Test
    fun `los resultados son solo de lo que se busco`() {
        val search = BookSearch("he", wholeWord = true)
        assertTrue(search.isFor(" he ", wholeWord = true))
        assertFalse(search.isFor("a", wholeWord = true))
        assertFalse(search.isFor("he", wholeWord = false))
    }

    @Test
    fun `antes del resultado va lo que queda de su frase`() {
        assertEquals("", hitLead(""))
        assertEquals("Decía mucho bien del ", hitLead("Decía mucho bien del "))
        assertEquals("—¿Qué ", hitLead("quitarles a todos las vidas. —¿Qué "))
        assertEquals("—¿Qué ", hitLead("quitarles a todos «las vidas.» —¿Qué "))
    }

    @Test
    fun `una frase larga se corta entre palabras`() {
        assertEquals(
            "…descubren treinta o pocos más desaforados ",
            hitLead("porque ves allí, amigo Sancho Panza, donde se descubren treinta o pocos más desaforados "),
        )
    }
}
