package io.github.guscoria.metanoiaatril.data.book

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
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

/** Imágenes de portada que el usuario elige y encuadra para sus colecciones (docs/11, P-1 a P-3 y R-1). */
@Singleton
class CollectionCovers @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val dir = File(context.filesDir, "collection-covers")

    /**
     * Lee [uri] para elegir el encuadre: reducida a [WORKING_SIZE] píxeles por el lado largo, que bastan para recortar y
     * caben en memoria. Null si no se pudo leer.
     */
    suspend fun load(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            // ImageDecoder respeta la orientación de las fotos de la cámara y no carga la imagen entera en memoria.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = (WORKING_SIZE.toFloat() / maxOf(info.size.width, info.size.height)).coerceAtMost(1f)
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } catch (e: IOException) {
            Log.w(TAG, "No se pudo leer la imagen $uri", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Sin permiso para leer $uri", e)
            null
        }
    }

    /**
     * Guarda la parte [crop] de [image], reducida a la medida de una portada. Devuelve su ruta, o null si no se pudo
     * guardar. Cada imagen tiene un nombre nuevo, para que la pantalla note el cambio.
     */
    suspend fun save(image: Bitmap, crop: Rect): String? = withContext(Dispatchers.IO) {
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        try {
            val part = Bitmap.createBitmap(image, crop.left, crop.top, crop.width(), crop.height())
            val cover = if (part.width > WIDTH) part.scale(WIDTH, HEIGHT) else part
            dir.mkdirs()
            FileOutputStream(file).use { cover.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            file.absolutePath
        } catch (e: IOException) {
            Log.w(TAG, "No se pudo guardar la portada", e)
            file.delete()
            null
        }
    }

    /** Solo borra imágenes de esta carpeta. */
    fun delete(path: String) {
        val file = File(path)
        if (file.parentFile == dir) file.delete()
    }

    private companion object {
        const val TAG = "CollectionCovers"

        const val WORKING_SIZE = 2048

        // Las mismas medidas que las portadas de los libros (BookFiles).
        const val WIDTH = 400
        const val HEIGHT = 600
        const val QUALITY = 85
    }
}
