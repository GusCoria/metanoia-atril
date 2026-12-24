package io.github.guscoria.metanoiaatril.epub

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.guscoria.metanoiaatril.data.font.FontStore
import javax.inject.Inject
import javax.inject.Singleton
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.cover
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.data.Container
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.resource.Resource
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/** Resultado de abrir un archivo con Readium. */
sealed interface EpubOpenResult {
    /** El llamador es responsable de cerrar la publicación. */
    data class Success(val publication: Publication) : EpubOpenResult

    /** No es un EPUB (RF-IMP-007), o está tan dañado que no se reconoce como tal. */
    data object NotEpub : EpubOpenResult

    /** No se pudo leer el archivo: ya no existe o se perdió el permiso de acceso. */
    data class Unreadable(val detail: String) : EpubOpenResult

    /** Se reconoce como EPUB, pero su contenido no se puede interpretar (RF-IMP-004). */
    data class Damaged(val detail: String) : EpubOpenResult
}

/** Abre EPUB con Readium. Único punto de la app que conoce los detalles de apertura de Readium. */
@Singleton
class EpubOpener @Inject constructor(@ApplicationContext context: Context, private val fonts: FontStore) {
    // Readium exige un HttpClient aunque solo abramos archivos locales; la app no tiene permiso INTERNET.
    private val httpClient = DefaultHttpClient()
    private val assetRetriever = AssetRetriever(context.contentResolver, httpClient)
    private val publicationOpener = PublicationOpener(
        publicationParser = DefaultPublicationParser(context, httpClient, assetRetriever, pdfFactory = null),
    )

    /** La portada de [uri]; null si no tiene o no se puede abrir. */
    suspend fun cover(uri: Uri): Bitmap? = (open(uri) as? EpubOpenResult.Success)?.publication?.let { publication ->
        try {
            publication.cover()
        } finally {
            publication.close()
        }
    }

    suspend fun open(uri: Uri): EpubOpenResult = try {
        openOrError(uri)
    } catch (e: IllegalArgumentException) {
        // Un documento SAF que ya no existe hace que el proveedor lance esta excepción, y Readium no la captura.
        EpubOpenResult.Unreadable(e.message ?: e.toString())
    } catch (e: SecurityException) {
        // Permiso SAF revocado (por ejemplo, el usuario retiró el acceso a la carpeta).
        EpubOpenResult.Unreadable(e.message ?: e.toString())
    }

    private suspend fun openOrError(uri: Uri): EpubOpenResult {
        val url = uri.toAbsoluteUrl() ?: return EpubOpenResult.Unreadable("URI no válida: $uri")
        val asset = assetRetriever.retrieve(url).getOrElse { error ->
            return when (error) {
                is AssetRetriever.RetrieveUrlError.FormatNotSupported -> EpubOpenResult.NotEpub
                else -> EpubOpenResult.Unreadable(error.message)
            }
        }
        // El onCreatePublication del constructor no sirve: Readium 3.4.0 no lo llama y ejecuta este dos veces.
        val opened = publicationOpener.open(asset, allowUserInteraction = false, onCreatePublication = {
            fitPagesToScreen()
            container = WithFonts(container, fonts)
        })
        val publication = opened.getOrElse { error ->
            asset.close()
            return when (error) {
                is PublicationOpener.OpenError.FormatNotSupported -> EpubOpenResult.NotEpub
                is PublicationOpener.OpenError.Reading -> EpubOpenResult.Damaged(error.message)
            }
        }
        if (!publication.conformsTo(Publication.Profile.EPUB)) {
            publication.close()
            return EpubOpenResult.NotEpub
        }
        return EpubOpenResult.Success(publication)
    }
}

/** Readium solo sirve a las páginas los archivos del libro y los de la app: las letras se añaden a los del libro. */
private class WithFonts(private val book: Container<Resource>, private val fonts: FontStore) : Container<Resource> by book {
    override fun get(url: Url): Resource? = fonts.resource(url) ?: book[url]
}
