package io.github.guscoria.metanoiaatril.prototype

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/**
 * PROTOTIPO: abre un EPUB desde un Uri de SAF con Readium y expone el resultado.
 * Sin base de datos ni persistencia. Sirve para validar el flujo (ver docs/05-propuesta-fase-1.md).
 */
class ReaderPrototypeViewModel(application: Application) : AndroidViewModel(application) {

    sealed interface State {
        data object Idle : State
        data object Loading : State
        data class Error(val message: String) : State
        data class Ready(val publication: Publication) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    // El cliente HTTP es requisito de la API de Readium; aquí solo se abren archivos locales.
    private val httpClient = DefaultHttpClient()
    private val assetRetriever = AssetRetriever(application.contentResolver, httpClient)
    private val publicationOpener = PublicationOpener(
        publicationParser = DefaultPublicationParser(
            application,
            httpClient = httpClient,
            assetRetriever = assetRetriever,
            pdfFactory = null,
        ),
    )

    fun open(uri: Uri) {
        _state.value = State.Loading
        viewModelScope.launch {
            val url = AbsoluteUrl(uri.toString())
            if (url == null) {
                _state.value = State.Error("URI no válida")
                return@launch
            }
            val asset = assetRetriever.retrieve(url).getOrElse {
                _state.value = State.Error(it.message)
                return@launch
            }
            val publication = publicationOpener.open(asset, allowUserInteraction = false).getOrElse {
                _state.value = State.Error(it.message)
                return@launch
            }
            if (!publication.conformsTo(Publication.Profile.EPUB)) {
                publication.close()
                _state.value = State.Error("El archivo no es un EPUB")
                return@launch
            }
            // Prototipo: no se cierra la publicación anterior (el navegador aún podría usarla).
            _state.value = State.Ready(publication)
        }
    }

    override fun onCleared() {
        (_state.value as? State.Ready)?.publication?.close()
    }
}
