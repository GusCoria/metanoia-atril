package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import androidx.core.graphics.scale
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Imágenes de portada que el usuario elige para sus colecciones (docs/11, P-1 a P-3). */
@Singleton
class CollectionCovers @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val dir = File(context.filesDir, "collection-covers")

    /**
     * Guarda una copia de [uri] recortada al centro con la forma de una portada (2:3) y reducida. Devuelve su ruta, o null
     * si la imagen no se pudo leer o guardar. Cada imagen tiene un nombre nuevo, para que la pantalla note el cambio.
     */
    suspend fun save(uri: Uri): String? = withContext(Dispatchers.IO) {
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        try {
            // ImageDecoder respeta la orientación de las fotos de la cámara y no carga la imagen entera en memoria.
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = maxOf(WIDTH.toFloat() / info.size.width, HEIGHT.toFloat() / info.size.height).coerceAtMost(1f)
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            dir.mkdirs()
            FileOutputStream(file).use { bitmap.croppedToCover().compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            file.absolutePath
        } catch (e: IOException) {
            Log.w(TAG, "No se pudo usar la imagen $uri", e)
            file.delete()
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Sin permiso para leer $uri", e)
            null
        }
    }

    /** Solo borra imágenes de esta carpeta. */
    fun delete(path: String) {
        val file = File(path)
        if (file.parentFile == dir) file.delete()
    }

    private fun Bitmap.croppedToCover(): Bitmap {
        val w = minOf(width, height * 2 / 3).coerceAtLeast(1)
        val h = minOf(height, width * 3 / 2).coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(this, (width - w) / 2, (height - h) / 2, w, h)
        return if (cropped.width > WIDTH) cropped.scale(WIDTH, HEIGHT) else cropped
    }

    private companion object {
        const val TAG = "CollectionCovers"

        // Las mismas medidas que las portadas de los libros (BookFiles).
        const val WIDTH = 400
        const val HEIGHT = 600
        const val QUALITY = 85
    }
}
