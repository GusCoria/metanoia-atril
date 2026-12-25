package io.github.guscoria.metanoiaatril.data.book

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Copia un flujo y calcula su SHA-256 en una sola pasada (el EPUB se lee una única vez al importar). */
object ContentHasher {
    private const val BUFFER_SIZE = 64 * 1024

    /** Devuelve la huella en hexadecimal en minúsculas. No cierra los flujos. */
    fun copyAndHash(input: InputStream, output: OutputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
            output.write(buffer, 0, read)
        }
        return digest.hex()
    }

    /** Solo la huella. No cierra el flujo. */
    fun hash(input: InputStream): String = copyAndHash(input, Nowhere)

    /** La huella de lo que haya pasado por [this], y lo deja a cero. */
    fun MessageDigest.hex(): String = digest().joinToString("") { "%02x".format(it) }

    internal object Nowhere : OutputStream() {
        override fun write(b: Int) = Unit

        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }
}
