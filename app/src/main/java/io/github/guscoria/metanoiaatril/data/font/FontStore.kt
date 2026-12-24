package io.github.guscoria.metanoiaatril.data.font

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.settings.ReaderFont
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.file.FileResource
import org.readium.r2.shared.util.resource.InMemoryResource
import org.readium.r2.shared.util.resource.Resource

/**
 * Letras que no trae Readium: las importadas (RF-LECT-006), copiadas dentro de la app, y Newsreader. El identificador de
 * una importada es el nombre de su archivo.
 */
@Singleton
class FontStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val files: BookFiles,
) {
    private val drafts = File(context.cacheDir, "fonts")

    /** Copia temporal de [uri] para verla antes de añadirla; null si no es una letra TTF u OTF o no se pudo leer. */
    fun draft(uri: Uri): File? = try {
        discardDraft()
        drafts.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            // Antes de copiar: se puede elegir cualquier archivo, también un vídeo enorme.
            val header = ByteArray(4)
            val extension = if (input.read(header) == header.size) fontExtension(header) else null
            extension?.let {
                val file = File(drafts, fontFileName(files.displayName(uri), it))
                file.outputStream().use { output ->
                    output.write(header)
                    input.copyTo(output)
                }
                file.takeIf(::isFont)
            }
        }
    } catch (e: IOException) {
        Log.w(TAG, "No se pudo copiar la letra", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Sin permiso para leer la letra", e)
        null
    } catch (e: IllegalArgumentException) {
        // Algunos proveedores responden así cuando el documento ya no existe.
        Log.w(TAG, "La letra ya no existe", e)
        null
    }

    fun discardDraft() {
        drafts.deleteRecursively()
    }

    /** Guarda la copia temporal y devuelve su identificador. Sin espacio, lanza la IOException. */
    fun keep(draft: File): String {
        val dir = fontsDir(context).apply { mkdirs() }
        val name = generateSequence(1) { it + 1 }
            .map { if (it == 1) draft.name else "${draft.nameWithoutExtension}-$it.${draft.extension}" }
            .first { !File(dir, it).exists() }
        draft.copyTo(File(dir, name))
        draft.delete()
        return name
    }

    fun delete(id: String) {
        fontsDir(context).resolve(id).delete()
    }

    /** Las que hay que declarar al lector. */
    fun ids(): List<String> = listOf(NEWSREADER) + fontsDir(context).list().orEmpty()

    /** El archivo de una letra pedida por la página con su [fontUrl]; null si [url] es otra cosa. */
    @SuppressLint("ResourceType") // openRawResource abre cualquier recurso que sea un archivo; así Newsreader no se duplica en raw.
    fun resource(url: Url): Resource? {
        val id = url.toString().substringAfter(BASE_URL, "")
        return when (id) {
            "" -> null
            NEWSREADER -> InMemoryResource(context.resources.openRawResource(R.font.newsreader).use { it.readBytes() })
            // Solo los de la lista: la dirección la escribe la página, que podría pedir otro archivo de la app.
            in ids() -> FileResource(File(fontsDir(context), id))
            else -> null
        }
    }

    companion object {
        private const val TAG = "FontStore"

        val NEWSREADER = ReaderFont.NEWSREADER.name

        // El mismo origen que Readium da a las páginas del libro: desde otro, el WebView no dejaría cargar la letra.
        private const val BASE_URL = "https://readium_package/atril-fonts/"

        fun fontUrl(id: String): Url = requireNotNull(Url(BASE_URL + id))
    }
}

internal fun fontsDir(context: Context) = File(context.filesDir, "fonts")

internal fun isFont(file: File) = Typeface.Builder(file).build() != null

/** Por los primeros bytes: el nombre del archivo puede mentir. Una colección (TTC) no vale: el lector no las admite. */
internal fun fontExtension(header: ByteArray): String? = when (header.toString(Charsets.ISO_8859_1)) {
    "\u0000\u0001\u0000\u0000", "true" -> "ttf"
    "OTTO" -> "otf"
    else -> null
}

/** Nombre seguro para guardarla y para su dirección. */
internal fun fontFileName(displayName: String?, extension: String): String {
    val base = displayName.orEmpty().substringBeforeLast('.').replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-').take(60)
    return "${base.ifEmpty { "letra" }}.$extension"
}
