package io.github.guscoria.metanoiaatril.ui.reader

import android.graphics.RectF
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.db.HighlightEntity
import io.github.guscoria.metanoiaatril.data.reading.SessionMeter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.readium.r2.navigator.SelectableNavigator
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

/** Para qué se elige con un toque una frase o, para un marcador en continuo, un renglón. */
enum class SentencePick { LISTEN, MARK, BOOKMARK }

/** Libro abierto en el lector. La publicación pertenece a [ReaderViewModel], que la cierra. */
class OpenBook(
    val bookId: Long,
    val publication: Publication,
    initialLocator: Locator?,
    initialPreferences: EpubPreferences,
    /** Mide el tiempo de lectura; vive aquí para que girar la pantalla no parta la sesión. */
    val readingMeter: SessionMeter,
    /** false al abrir desde una nota: se consulta sin mover la posición ni el progreso de lectura (RF-NOT-016). */
    val savesPosition: Boolean = true,
) {
    /** Última ubicación conocida: se usa como posición inicial si el navegador se vuelve a crear (rotación). */
    @Volatile
    var lastLocator: Locator? = initialLocator

    /** Preferencias vigentes: el navegador recreado arranca con ellas, sin un parpadeo con las predeterminadas. */
    @Volatile
    var preferences: EpubPreferences = initialPreferences

    /** Toques en la zona central del texto (los bordes pasan página): muestran u ocultan los controles. */
    val centerTaps = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Toques en los márgenes laterales, que están fuera del navegador: su x en la ventana. */
    val marginTaps = MutableSharedFlow<Float>(extraBufferCapacity = 1)

    /** Hasta dónde baja la cabecera en la ventana, en píxeles; 0 si está oculta. */
    val headerBottom = MutableStateFlow(0)

    /** Botón Escuchar: el fragmento empieza la lectura en voz alta desde el primer elemento visible. */
    val listenRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Si no es null, el siguiente toque elige una frase o un renglón para ese fin. */
    val picking = MutableStateFlow<SentencePick?>(null)

    /** Se empieza a elegir o se cancela: se va el botón que tenía el foco de TalkBack. */
    val pickToggled = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Renglones tocados para ponerles un marcador (docs/03, §9.6). */
    val pickedLines = MutableSharedFlow<PageStart>(extraBufferCapacity = 1)

    /** Saltos pedidos desde el índice (RF-LECT-002) o para volver a la marca. */
    val jumpRequests = MutableSharedFlow<Locator>(extraBufferCapacity = 1)

    /** La lista de resultados tapa el libro (docs/14, etapa 1). */
    val searchOpen = MutableStateFlow(false)

    /** Esa lista o una hoja del lector están abiertas: TalkBack no debe seguir por el libro, que queda detrás. */
    val covered = MutableStateFlow(false)

    /** Resultado de la búsqueda abierto en la página: lo pone el fragmento al llegar, y lo marca. */
    val found = MutableStateFlow<Locator?>(null)

    /** Dónde ha quedado [found] en la ventana, para no taparlo; null si no se sabe o ya no importa. */
    val foundArea = MutableStateFlow<RectF?>(null)

    /**
     * Salto de la búsqueda, a un resultado o de vuelta: al revés que [jumpRequests], no lleva la voz (MA-6). Se conserva
     * mientras no se pase de página, para volver al resultado al girar la pantalla.
     */
    val searchJump = MutableStateFlow<SearchJump?>(null)

    /** Se ha cerrado la lista o la barra de resultados sin ir a otra página: TalkBack sigue por la que se ve. */
    val searchClosed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun clearFound() {
        found.value = null
        leaveFound()
    }

    /** Se ha pasado de página: el resultado sigue marcado, pero ya no hay que apartarse ni volver a él. */
    fun leaveFound() {
        searchJump.value = null
        foundArea.value = null
    }

    /** Deslizar hacia arriba en modo paginado: abre el panel de ajustes. */
    val settingsGestures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Intento de pasar de página estando en la última: el libro se da por terminado (docs/03, §1.1). */
    val finishRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Hay texto seleccionado: se muestra la hoja de acciones (RF-SEL-001) en lugar del menú de Android. */
    val selecting = MutableStateFlow(false)

    /** Se está arrastrando un tirador de la selección: la hoja espera a que se suelte (S-12). */
    val draggingSelection = MutableStateFlow(false)

    /** Navegador vigente, para leer o quitar la selección; null mientras no hay vista. */
    @Volatile
    var selectable: SelectableNavigator? = null

    /** Resaltados del libro (RF-MAR-003), que el fragmento dibuja. */
    val highlights = MutableStateFlow<List<HighlightEntity>>(emptyList())

    /** Marcadores del libro, también los que se acaban de poner o quitar. */
    val bookmarks = MutableStateFlow<List<BookmarkEntity>>(emptyList())

    /** Los de la página que se ve: con alguno, el botón de la barra los quita y, en paginado, sale la cinta. */
    val pageBookmarks = MutableStateFlow<Set<String>>(emptySet())

    /** Principio de la página que se ve, para marcarla; null sin vista o si aún no se puede leer. */
    @Volatile
    var pageStart: (suspend () -> PageStart?)? = null

    /** De estos marcadores, los de la página que se ve en este momento; null sin vista o si aún no se puede leer. */
    @Volatile
    var onVisiblePage: (suspend (List<BookmarkEntity>) -> Set<String>?)? = null

    /** Resaltado tocado: se muestra su hoja (docs/10, etapa 4). Readium lo avisa desde otro hilo. */
    val tappedHighlight = MutableStateFlow<TappedHighlight?>(null)

    /** Pregunta al navegador si la selección sigue en la página siguiente (S-2); null sin vista. */
    @Volatile
    var selectionContinues: (suspend () -> Boolean)? = null

    /** Recorta la selección a la página visible (solo paginado); null sin vista. */
    @Volatile
    var clampSelection: (suspend () -> Unit)? = null

    /** La marca "dónde me quedé" a partir de la selección (D-TTS-4); null sin vista o si no se pudo leer. */
    @Volatile
    var selectionMark: (suspend () -> Locator?)? = null

    /** Se resaltó hasta el final de la página: al pasar a la siguiente se selecciona su primera palabra (S-2). */
    val continueSelection = MutableStateFlow(false)

    /** Zona del texto seleccionado, en píxeles de la ventana: la hoja se coloca donde no la tape. */
    val selectionArea = MutableStateFlow<RectF?>(null)

    /** El texto seleccionado; null hasta que se lee. */
    val selectionText = MutableStateFlow<String?>(null)

    /** Progreso que muestra el pie del lector. */
    val progress = MutableStateFlow(ReadingProgress(totalProgression = initialLocator?.locations?.totalProgression ?: 0.0))
}

/**
 * Progreso de lectura. Las páginas del libro son las "posiciones" de Readium (unos 1024 caracteres): estables
 * aunque cambie la letra. Las del capítulo son las pantallas reales del capítulo actual (solo en modo paginado).
 */
data class ReadingProgress(
    val totalProgression: Double,
    val bookPage: Int? = null,
    val bookPages: Int? = null,
    val chapterPage: Int? = null,
    val chapterPages: Int? = null,
    /** Título del capítulo según la tabla de contenidos del EPUB. */
    val chapterTitle: String? = null,
)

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

/**
 * Salto de la búsqueda; [repeats], cuántas veces ha salido ya ese mismo pasaje en el capítulo, como en un estribillo. No
 * es data class: tocar otra vez el mismo resultado también es un salto. [read]: con TalkBack, el foco pasa al texto.
 */
class SearchJump(val target: Locator, val repeats: Int = 0, val read: Boolean = true) {
    /** false: de vuelta a donde se leía. */
    val isHit = target.text.highlight != null
}

/** Resaltado tocado y su zona en la ventana (null si Readium no la da). */
data class TappedHighlight(val id: String, val area: RectF?)
