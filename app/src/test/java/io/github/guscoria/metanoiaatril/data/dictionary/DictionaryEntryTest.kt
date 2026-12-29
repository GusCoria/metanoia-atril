package io.github.guscoria.metanoiaatril.data.dictionary

import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryEntryTest {
    private fun parts(body: String, types: String) = entryParts(body.toByteArray(), types).map { "${it.type}:${it.text}" }

    @Test
    fun `separa las partes de una entrada`() {
        assertEquals(listOf("h:<b>pío</b>"), parts("<b>pío</b>", "h"))
        assertEquals(listOf("t:pip", "m:pío"), parts("pip\u0000pío", "tm"))
        assertEquals(listOf("t:pip", "m:pío"), parts("tpip\u0000mpío\u0000", ""))
        // Un archivo de tres bytes en medio.
        assertEquals(listOf("m:a", "m:b"), parts("a\u0000\u0000\u0000\u0000\u0003xyzb", "mPm"))
        assertEquals(listOf("m:a", "m:b"), parts("ma\u0000W\u0000\u0000\u0000\u0002xymb\u0000", ""))
    }

    @Test
    fun `primero la palabra del libro y luego aquellas de las que es una forma`() {
        fun order(text: String, vararg words: String) = words.map { DictionaryEntry(it, emptyList()) }.closestFirst(text).map { it.word }
        assertEquals(listOf("left", "leave", "Left"), order("«left»", "leave", "Left", "left"))
        assertEquals(listOf("was", "be", "Was", "WA"), order("was", "WA", "Was", "be", "was"))
        assertEquals(listOf("house", "House"), order("houses", "House", "house"))
        // Con mayúscula puede ser un nombre o el principio de una frase: no se apartan.
        assertEquals(listOf("Left", "left", "leave"), order("Left", "leave", "Left", "left"))
        assertEquals(listOf("ir", "irse", "ser"), order("fue", "ir", "irse", "ser"))
        // Las siglas, sí, salvo que en el libro vaya entera en mayúsculas. Una letra sola no son siglas.
        assertEquals(listOf("No", "no", "No.", "NO"), order("—No", "NO", "No", "no", "No."))
        assertEquals(listOf("no", "No", "NO"), order("no", "NO", "No", "no"))
        assertEquals(listOf("US", "Us", "us", "U.S."), order("US", "US", "Us", "us", "U.S."))
        assertEquals(listOf("Is", "I", "be", "IS"), order("Is", "IS", "I", "Is", "be"))
    }

    @Test
    fun `una entrada mal hecha no falla`() {
        assertEquals(emptyList<String>(), parts("", "m"))
        assertEquals(listOf("t:pip"), parts("pip", "tm"))
        assertEquals(emptyList<String>(), parts("W\u007F\u007F\u007F\u007Fx", ""))
        assertEquals(emptyList<String>(), parts("W\u0000", ""))
    }

    @Test
    fun `busca sin los signos de alrededor y cuenta las palabras`() {
        assertEquals(listOf("«peeped,»", "peeped"), searchKeys("«Peeped,»"))
        assertEquals(listOf("don't"), searchKeys("Don’t"))
        assertEquals(listOf("—"), searchKeys("—"))
        assertEquals(emptyList<String>(), searchKeys(" "))
        assertEquals(listOf(1, 3, 4, 0), listOf("peep", "give — it\nup", "had peeped into the", "…").map(::wordCount))
    }
}
