package io.github.guscoria.metanoiaatril.ui.reader

import javax.inject.Inject
import javax.inject.Singleton
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

/** Libro abierto en el lector. La publicación pertenece a [ReaderViewModel], que la cierra. */
class OpenBook(val bookId: Long, val publication: Publication, initialLocator: Locator?) {
    /** Última ubicación conocida: se usa como posición inicial si el navegador se vuelve a crear (rotación). */
    @Volatile
    var lastLocator: Locator? = initialLocator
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
