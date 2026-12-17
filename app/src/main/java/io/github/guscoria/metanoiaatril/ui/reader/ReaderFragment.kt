package io.github.guscoria.metanoiaatril.ui.reader

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import javax.inject.Inject
import kotlin.math.abs
import androidx.compose.ui.graphics.toArgb
import io.github.guscoria.metanoiaatril.tts.TtsController
import io.github.guscoria.metanoiaatril.ui.theme.accent
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator

/**
 * Anfitrión del navegador EPUB de Readium (D-LEC-1). Existe porque Readium exige fijar la
 * FragmentFactory antes de super.onCreate, algo que AndroidFragment de Compose no permite hacer directamente.
 */
@OptIn(ExperimentalReadiumApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
@AndroidEntryPoint
class ReaderFragment : Fragment() {

    @Inject lateinit var session: ReaderSession

    @Inject lateinit var repository: BookRepository

    @Inject lateinit var settingsRepository: ReaderSettingsRepository

    @Inject lateinit var ttsController: TtsController

    override fun onCreate(savedInstanceState: Bundle?) {
        val book = session.current
        childFragmentManager.fragmentFactory = book?.let(::navigatorFactory) ?: EpubNavigatorFragment.createDummyFactory()
        super.onCreate(savedInstanceState)
        // Nunca se usa el navegador que Android restaura: su estado puede ser antiguo (Compose lo guarda en otro
        // momento) y, tras la muerte del proceso, llega sin publicación y falla. Se descarta y onCreateView crea uno
        // nuevo desde OpenBook.lastLocator, que se actualiza en cada cambio de página y, tras la muerte del proceso,
        // viene de Room.
        childFragmentManager.findFragmentByTag(NAVIGATOR_TAG)?.let {
            childFragmentManager.beginTransaction().remove(it).commitNow()
        }
        // Sin publicación abierta (proceso recreado), este fragmento sobra: ReaderScreen crea otro cuando esté lista.
        if (book == null) parentFragmentManager.beginTransaction().remove(this).commit()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = FragmentContainerView(requireContext()).apply { id = R.id.reader_navigator_container }
        val book = session.current
        if (book != null && navigator() == null) addNavigator(book)
        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val book = session.current ?: return
        navigator()?.let { bind(it, book) }
        recreateNavigatorOnResize(view, book)
    }

    private fun navigator() = childFragmentManager.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment

    private fun addNavigator(book: OpenBook) {
        childFragmentManager.fragmentFactory = navigatorFactory(book)
        childFragmentManager.beginTransaction()
            .replace(R.id.reader_navigator_container, EpubNavigatorFragment::class.java, Bundle(), NAVIGATOR_TAG)
            .commitNow()
    }

    private fun navigatorFactory(book: OpenBook) = EpubNavigatorFactory(book.publication).createFragmentFactory(
        initialLocator = book.lastLocator,
        initialPreferences = book.preferences,
        paginationListener = object : EpubNavigatorFragment.PaginationListener {
            override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
                book.progress.update { it.copy(chapterPage = pageIndex + 1, chapterPages = totalPages) }
            }
        },
        // ReaderScreen ya aplica las barras del sistema. Si Readium también las aplica, lo hace tras la
        // primera maquetación, el texto se repagina y la posición restaurada retrocede una página.
        configuration = EpubNavigatorFragment.Configuration().apply { shouldApplyInsetsPadding = false },
    )

    /** Conecta el navegador con la app: toques, posición, ajustes y teclas de volumen. */
    private fun bind(navigator: EpubNavigatorFragment, book: OpenBook) {
        // Toques en los bordes y teclas de dirección cambian de página; un toque en el centro muestra u oculta
        // los controles (RF-LECT-004). El orden importa: el adaptador consume los toques de los bordes.
        navigator.addInputListener(DirectionalNavigationAdapter(navigator))
        navigator.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean = book.centerTaps.tryEmit(Unit)

            // Gesto perpendicular al paso de página para abrir el panel: hacia arriba en paginado,
            // hacia un lado en continuo. Así nunca se confunde con pasar página ni con desplazar el texto.
            override fun onDrag(event: DragEvent): Boolean {
                if (event.type != DragEvent.Type.End) return false
                val threshold = SETTINGS_GESTURE_DP * resources.displayMetrics.density
                val (dx, dy) = event.offset.x to event.offset.y
                val opens = if (book.preferences.scroll == true) {
                    abs(dx) > threshold && abs(dx) > GESTURE_DOMINANCE * abs(dy)
                } else {
                    -dy > threshold && abs(dy) > GESTURE_DOMINANCE * abs(dx)
                }
                return opens && book.settingsGestures.tryEmit(Unit)
            }
        })
        boundNavigatorJob?.cancel()
        boundNavigatorJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { followSpeech(navigator, book) }
                launch {
                    book.listenRequests.collect {
                        if (ttsController.session.value?.bookId == book.bookId) {
                            ttsController.togglePlayPause()
                        } else {
                            ttsController.start(book.bookId, book.publication, navigator.firstVisibleElementLocator())
                        }
                    }
                }
                launch {
                    navigator.currentLocator.collect { locator ->
                        book.lastLocator = locator
                        book.progress.update {
                            it.copy(
                                totalProgression = locator.locations.totalProgression ?: it.totalProgression,
                                bookPage = locator.locations.position ?: it.bookPage,
                                chapterTitle = locator.title ?: it.chapterTitle,
                            )
                        }
                        repository.savePosition(book.bookId, locator)
                    }
                }
                val host = activity as? VolumeKeyHost
                try {
                    settingsRepository.settings.collect { settings ->
                        highlightTint = settings.theme.accent.copy(alpha = HIGHLIGHT_ALPHA).toArgb()
                        val preferences = settings.toEpubPreferences()
                        val changed = preferences != book.preferences
                        // RF-LECT-009: el panel no hace perder la posición. Tras repaginar, Readium conserva la fracción
                        // de la página, que apunta a otro texto; se ancla al primer elemento visible (su selector CSS).
                        val anchor = if (changed) navigator.firstVisibleElementLocator() ?: book.lastLocator else null
                        book.preferences = preferences
                        navigator.submitPreferences(preferences)
                        // Los scripts del WebView se ejecutan en orden: esto se aplica después de la repaginación.
                        anchor?.let {
                            // shortcut: espera fija a que Readium repagine; cambiar si Readium expone un aviso de fin de maquetación.
                            delay(REFLOW_SETTLE_MS)
                            navigator.go(it, false)
                        }
                        host?.volumeKeyHandler = if (settings.volumeKeys) {
                            { forward -> if (forward) navigator.goForward(false) else navigator.goBackward(false) }
                        } else {
                            null
                        }
                    }
                } finally {
                    host?.volumeKeyHandler = null
                }
            }
        }
    }

    private var boundNavigatorJob: Job? = null

    private var highlightTint = 0

    /**
     * RF-TTS-005: resalta el párrafo que se lee y pasa de página para mantenerlo visible. El seguimiento se limita a
     * una vez por segundo, como recomienda Readium, para no saturar el WebView.
     */
    private suspend fun followSpeech(navigator: EpubNavigatorFragment, book: OpenBook) = coroutineScope {
        val utterances = ttsController.session
            .flatMapLatest { session ->
                if (session?.bookId == book.bookId) session.navigator.location.map { it.utteranceLocator } else flowOf(null)
            }
            .distinctUntilChanged()
        launch {
            utterances.collect { locator ->
                val decorations = locator
                    ?.let { listOf(Decoration(TTS_DECORATION_ID, it, Decoration.Style.Highlight(tint = highlightTint))) }
                    .orEmpty()
                navigator.applyDecorations(decorations, TTS_DECORATION_GROUP)
            }
        }
        launch {
            ttsController.session
                .flatMapLatest { session ->
                    if (session?.bookId == book.bookId) {
                        session.navigator.location.sample(FOLLOW_INTERVAL_MS).map { it.tokenLocator ?: it.utteranceLocator }
                    } else {
                        flowOf(null)
                    }
                }
                .distinctUntilChanged()
                .collect { locator -> locator?.let { navigator.go(it, false) } }
        }
    }

    /**
     * Si el área de lectura cambia de tamaño con el libro cargado (márgenes, ventana múltiple, plegables), Readium
     * deja las columnas desalineadas y la página desplazada. Se recrea el navegador en la ubicación previa al cambio,
     * igual que al rotar (RF-LECT-009: el panel no hace perder la posición).
     */
    private fun recreateNavigatorOnResize(view: View, book: OpenBook) {
        view.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val firstLayout = oldRight - oldLeft == 0
            val sameSize = right - left == oldRight - oldLeft && bottom - top == oldBottom - oldTop
            if (firstLayout || sameSize) return@addOnLayoutChangeListener
            // Se captura ya: Readium informará después de una ubicación desplazada por el cambio de tamaño.
            val anchor = book.lastLocator
            // No se puede cambiar de fragmento en mitad de una pasada de maquetación.
            view.post {
                if (!isAdded || this.view == null) return@post
                book.lastLocator = anchor
                addNavigator(book)
                navigator()?.let { bind(it, book) }
            }
        }
    }

    private companion object {
        const val NAVIGATOR_TAG = "EpubNavigatorFragment"
        const val SETTINGS_GESTURE_DP = 80
        const val GESTURE_DOMINANCE = 1.5f
        const val REFLOW_SETTLE_MS = 400L
        const val TTS_DECORATION_ID = "tts-utterance"
        const val TTS_DECORATION_GROUP = "tts"
        const val FOLLOW_INTERVAL_MS = 1_000L
        const val HIGHLIGHT_ALPHA = 0.3f
    }
}
