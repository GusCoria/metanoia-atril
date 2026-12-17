package io.github.guscoria.metanoiaatril.data.book

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ContentHasherTest {

    private fun hash(bytes: ByteArray): Pair<String, ByteArray> {
        val output = ByteArrayOutputStream()
        return ContentHasher.copyAndHash(ByteArrayInputStream(bytes), output) to output.toByteArray()
    }

    @Test
    fun `calcula el SHA-256 conocido y copia todo el contenido`() {
        val (digest, copied) = hash("abc".toByteArray())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest)
        assertArrayEquals("abc".toByteArray(), copied)
    }

    @Test
    fun `archivo vacío`() {
        val (digest, copied) = hash(ByteArray(0))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", digest)
        assertEquals(0, copied.size)
    }

    @Test
    fun `contenido mayor que el búfer se copia íntegro`() {
        val big = ByteArray(200_000) { (it % 251).toByte() }
        val (_, copied) = hash(big)
        assertArrayEquals(big, copied)
    }

    @Test
    fun `un byte distinto cambia la huella`() {
        val a = ByteArray(1000) { 1 }
        val b = a.copyOf().also { it[999] = 2 }
        assertNotEquals(hash(a).first, hash(b).first)
    }
}
