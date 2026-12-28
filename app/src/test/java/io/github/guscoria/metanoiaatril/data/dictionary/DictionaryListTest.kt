package io.github.guscoria.metanoiaatril.data.dictionary

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryListTest {
    private fun dictionary(id: String, name: String = id, to: String = "es", active: Boolean = false, missing: Boolean = false) =
        Dictionary(id, name, "en", to, "2026-11-26", 1, 1, "", active, missing)

    private fun List<Dictionary>.active() = filter { it.active }.map { it.id }

    @Test
    fun `el primero de cada par queda en uso y los siguientes no lo cambian`() {
        val list = listOf(dictionary("a"), dictionary("frances", to = "fr"), dictionary("b")).fold(emptyList(), List<Dictionary>::installing)
        assertEquals(listOf("a", "frances"), list.active())
        assertEquals(listOf("frances", "b"), list.choosing("b").active())
    }

    @Test
    fun `otra version ocupa el lugar de la anterior`() {
        val list = listOf(dictionary("a", active = true), dictionary("b"))
        assertEquals(listOf("b", "a2"), list.installing(dictionary("a2", name = "a")).map { it.id })
        assertEquals(listOf("a2"), list.installing(dictionary("a2", name = "a")).active())
        assertEquals(listOf("a"), list.installing(dictionary("b2", name = "b")).active())
    }

    @Test
    fun `sin el que se usaba, pasa al ultimo instalado del par`() {
        val list = listOf(dictionary("b"), dictionary("c"), dictionary("frances", to = "fr", active = true))
        assertEquals(listOf("c", "frances"), list.oneActivePerPair().active())
    }

    @Test
    fun `el que perdio su archivo no se usa hasta instalarlo otra vez`() {
        val list = listOf(dictionary("a", active = true, missing = true), dictionary("b")).oneActivePerPair()
        assertEquals(listOf("b"), list.filter { !it.missing }.active())
        assertEquals(listOf("a2"), list.installing(dictionary("a2", name = "a")).active())
    }

    @Test
    fun `en el lector salen los que se usan, primero los del idioma del libro`() {
        val french = dictionary("frances", active = true).copy(from = "fr")
        val list = listOf(dictionary("a", active = true), dictionary("b"), dictionary("perdido", to = "de", active = true, missing = true), french)
        assertEquals(listOf("a", "frances"), list.offeredFor("en").map { it.id })
        assertEquals(listOf("frances", "a"), list.offeredFor("fr").map { it.id })
    }

    @Test
    fun `una copia añade los que faltan sin quitar ni cambiar los de aqui`() {
        val here = listOf(dictionary("a", active = true))
        val copy = listOf(dictionary("otro", name = "a", active = true), dictionary("b", active = true), dictionary("frances", to = "fr", active = true))
        val list = here.union(copy)
        assertEquals(listOf("a", "b", "frances"), list.map { it.id })
        assertEquals(listOf("a", "frances"), list.active())
    }
}
