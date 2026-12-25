package io.github.guscoria.metanoiaatril.data.backup

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/**
 * Lo que sale de la contraseña de las copias (docs/12). Es lo que recuerda Atril: con ella se crean y se abren las copias,
 * pero no se puede saber cuál era la contraseña, que quizá se use en otros sitios.
 */
class BackupKey private constructor(internal val salt: ByteArray, internal val iterations: Int, private val secret: ByteArray) {

    internal fun mac(use: String, nonce: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(secret, algorithm))
        update(use.toByteArray())
        doFinal(nonce)
    }

    fun encoded(): String = "$iterations:${salt.base64()}:${secret.base64()}"

    companion object {
        /** Lo que recomienda OWASP para PBKDF2 con SHA-256: cada intento de adivinarla cuesta. */
        private const val ITERATIONS = 600_000

        /** Las de una copia manipulada podrían dejar el teléfono calculando durante horas. */
        private const val MAX_ITERATIONS = 5_000_000

        /** Tarda alrededor de un segundo, a propósito. */
        fun from(password: String, salt: ByteArray = random(16), iterations: Int = ITERATIONS): BackupKey {
            require(iterations in 1..MAX_ITERATIONS) { "Iteraciones fuera de límite: $iterations" }
            // Dos teclados pueden escribir la misma «ñ» de formas distintas.
            val spec = PBEKeySpec(Normalizer.normalize(password, Normalizer.Form.NFC).toCharArray(), salt, iterations, 256)
            return BackupKey(salt, iterations, SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
        }

        fun decode(encoded: String): BackupKey = encoded.split(':').let { (iterations, salt, secret) -> BackupKey(salt.bytes(), iterations.toInt(), secret.bytes()) }
    }
}

/** Lo que una copia cifrada lleva a la vista, para saber si una clave la abre. [nonce]: distinto en cada copia. */
internal class BackupLock private constructor(val salt: ByteArray, val iterations: Int, private val nonce: ByteArray, private val check: ByteArray) {

    fun opens(key: BackupKey): Boolean =
        key.iterations == iterations && key.salt.contentEquals(salt) && MessageDigest.isEqual(key.mac(CHECK, nonce), check)

    fun json(): JSONObject = JSONObject()
        .put("salt", salt.base64()).put("iterations", iterations).put("nonce", nonce.base64()).put("check", check.base64())

    /** Lo que se escriba queda cifrado en [output]. Hay que cerrarlo: el último bloque dice que está completa. */
    fun seal(output: OutputStream, key: BackupKey): OutputStream = Sealing(output, Blocks(key))

    /** Descifra [input]. Lanza IOException si algo cambió, falta o sobra. */
    fun open(input: InputStream, key: BackupKey): InputStream = Opening(input, Blocks(key))

    /**
     * AES-GCM por bloques: el de Android no entrega nada hasta comprobar el final, y una copia con libros no cabe en memoria.
     * Cada bloque lleva su número y si es el último, así que no se pueden cambiar de orden ni quitar. La clave es distinta en
     * cada copia: ese número no se repite nunca con la misma.
     */
    private inner class Blocks(key: BackupKey) {
        private val fileKey = SecretKeySpec(key.mac(FILE, nonce), "AES")
        private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        private var number = 0

        fun next(mode: Int, bytes: ByteArray, size: Int, last: Boolean): ByteArray {
            val iv = ByteBuffer.allocate(12).putInt(number++).put(if (last) 1 else 0).array()
            cipher.init(mode, fileKey, GCMParameterSpec(TAG * 8, iv))
            return cipher.doFinal(bytes, 0, size)
        }
    }

    private class Sealing(private val output: OutputStream, private val blocks: Blocks) : OutputStream() {
        private val block = ByteArray(BLOCK)
        private var size = 0
        private var closed = false

        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

        override fun write(b: ByteArray, off: Int, len: Int) {
            var from = off
            while (from < off + len) {
                // Un bloque lleno espera a saber si es el último.
                if (size == BLOCK) flushBlock(last = false)
                val count = minOf(BLOCK - size, off + len - from)
                b.copyInto(block, size, from, from + count)
                size += count
                from += count
            }
        }

        override fun close() {
            if (closed) return
            closed = true
            output.use { flushBlock(last = true) }
        }

        private fun flushBlock(last: Boolean) {
            output.write(blocks.next(Cipher.ENCRYPT_MODE, block, size, last))
            size = 0
        }
    }

    private class Opening(input: InputStream, private val blocks: Blocks) : InputStream() {
        private val source = PushbackInputStream(input)
        private val sealed = ByteArray(BLOCK + TAG)
        private var plain = ByteArray(0)
        private var position = 0
        private var finished = false

        override fun read(): Int = ByteArray(1).let { if (read(it, 0, 1) < 0) -1 else it[0].toInt() and 0xFF }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            while (position == plain.size) {
                if (finished) return -1
                readBlock()
            }
            val count = minOf(len, plain.size - position)
            plain.copyInto(b, off, position, position + count)
            position += count
            return count
        }

        private fun readBlock() {
            var size = 0
            while (size < sealed.size) {
                val count = source.read(sealed, size, sealed.size - size)
                if (count < 0) break
                size += count
            }
            val following = source.read()
            finished = following < 0
            if (!finished) source.unread(following)
            plain = try {
                blocks.next(Cipher.DECRYPT_MODE, sealed, size, finished)
            } catch (e: GeneralSecurityException) {
                throw IOException("La copia cifrada está dañada", e)
            }
            position = 0
        }

        override fun close() = source.close()
    }

    companion object {
        private const val BLOCK = 64 * 1024
        private const val TAG = 16
        private const val CHECK = "check"
        private const val FILE = "file"

        fun of(key: BackupKey): BackupLock = random(16).let { BackupLock(key.salt, key.iterations, it, key.mac(CHECK, it)) }

        fun from(json: JSONObject) =
            BackupLock(json.getString("salt").bytes(), json.getInt("iterations"), json.getString("nonce").bytes(), json.getString("check").bytes())
    }
}

private fun random(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)

private fun ByteArray.base64(): String = Base64.getEncoder().encodeToString(this)

private fun String.bytes(): ByteArray = Base64.getDecoder().decode(this)
