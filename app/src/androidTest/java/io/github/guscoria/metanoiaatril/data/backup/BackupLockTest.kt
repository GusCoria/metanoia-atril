package io.github.guscoria.metanoiaatril.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupLockTest {
    private val salt = ByteArray(16) { it.toByte() }
    private val key = BackupKey.from("contraseña €", salt, 1000)
    private val lock = BackupLock.of(key)

    private fun seal(plain: ByteArray) = ByteArrayOutputStream().also { out -> lock.seal(out, key).use { it.write(plain) } }.toByteArray()

    private fun open(sealed: ByteArray) = lock.open(ByteArrayInputStream(sealed), key).use { it.readBytes() }

    private fun assertDamaged(sealed: ByteArray) {
        assertThrows(IOException::class.java) { open(sealed) }
    }

    @Test
    fun laClaveSaleIgualEnCualquierSistemaYNoDependeDelTeclado() {
        // Calculada aparte, con Python: si cambiara, las copias de otros teléfonos no se abrirían.
        val expected = "5c8aaa049c09cca029a9f6864ae65ccae97cc275314c69d616e270370f6cc22d".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        assertArrayEquals(expected, Base64.getDecoder().decode(key.encoded().substringAfterLast(':')))
        assertTrue(lock.opens(BackupKey.from("contrasen\u0303a €", salt, 1000)))
        assertTrue(lock.opens(BackupKey.decode(key.encoded())))
        assertTrue(BackupLock.from(lock.json()).opens(key))
        assertFalse(lock.opens(BackupKey.from("contrasena €", salt, 1000)))
        assertFalse(lock.opens(BackupKey.from("contraseña €", iterations = 1000)))
    }

    @Test
    fun loCifradoVuelveIgualConCualquierTamano() {
        listOf(0, 1, BLOCK - 1, BLOCK, BLOCK + 1, 2 * BLOCK, 3 * BLOCK + 500).forEach { size ->
            val plain = Random(size).nextBytes(size)
            assertArrayEquals("$size", plain, open(seal(plain)))
        }
        // Dos copias de lo mismo no se parecen.
        val other = BackupLock.of(key)
        val plain = ByteArray(100)
        val sealed = ByteArrayOutputStream().also { out -> other.seal(out, key).use { it.write(plain) } }.toByteArray()
        assertNotEquals(seal(plain).toList(), sealed.toList())
        assertEquals(seal(plain).size, sealed.size)
    }

    @Test
    fun cualquierCambioSeNota() {
        val sealed = seal(Random(1).nextBytes(3 * BLOCK + 500))
        val block = BLOCK + 16
        listOf(0, block + 5, sealed.size - 1).forEach { at -> assertDamaged(sealed.copyOf().also { it[at] = (it[at] + 1).toByte() }) }
        // Cortada, también justo entre dos bloques.
        assertDamaged(sealed.copyOf(sealed.size - 1))
        assertDamaged(sealed.copyOf(2 * block))
        assertDamaged(ByteArray(0))
        // Con algo de más, sin un bloque o con dos cambiados de sitio.
        assertDamaged(sealed + 0)
        assertDamaged(sealed.copyOfRange(block, sealed.size))
        assertDamaged(sealed.copyOfRange(block, 2 * block) + sealed.copyOf(block) + sealed.copyOfRange(2 * block, sealed.size))
    }

    private companion object {
        const val BLOCK = 64 * 1024
    }
}
