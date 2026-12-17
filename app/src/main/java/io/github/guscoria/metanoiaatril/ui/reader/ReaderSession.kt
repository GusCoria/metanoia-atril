package io.github.guscoria.metanoiaatril.ui.reader

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

/** Libro abierto en el lector. La publicación pertenece a [ReaderViewModel], que la cierra. */
class OpenBook(
    val bookId: Long,
    val publication: Publication,
    initialLocator: Locator?,
    initialPreferences: EpubPreferences,
) {
    /** Última ubicación conocida: se usa como posición inicial si el navegador se vuelve a crear (rotación). */
    @Volatile
    var lastLocator: Locator? = initialLocator

    /** Preferencias vigentes: el navegador recreado arranca con ellas, sin un parpadeo con las predeterminadas. */
    @Volatile
    var preferences: EpubPreferences = initialPreferences

    /** Toques en la zona central del texto (los bordes pasan página): muestran u ocultan los controles. */
    val centerTaps = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

/**
 * Puente entre [ReaderViewModel] (dueño de la publicación) y [ReaderFragment], que Android puede
 * recrear por su cuenta y necesita la publicación en onCreate, antes de que Compose le pase nada.
 */
@Singleton
class ReaderSession @Inject constructor() {
    @Volatile
    var current: OpenBook? = null
}

/** La actividad anfitriona reenvía las teclas de volumen al lector cuando el ajuste está activo. */
interface VolumeKeyHost {
    /** Recibe true para avanzar (volumen abajo) y false para retroceder; null desactiva la función. */
    var volumeKeyHandler: ((forward: Boolean) -> Unit)?
}
