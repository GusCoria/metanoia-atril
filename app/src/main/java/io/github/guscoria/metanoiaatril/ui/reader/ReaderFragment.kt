package io.github.guscoria.metanoiaatril.ui.reader

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.core.view.descendants
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.collectLatest
import android.graphics.PointF
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.ActionMode
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withStarted
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import javax.inject.Inject
import kotlin.math.abs
import androidx.compose.ui.graphics.toArgb
import io.github.guscoria.metanoiaatril.tts.TtsController
import io.github.guscoria.metanoiaatril.ui.theme.accent
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.OverflowableNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.css.RsProperties
import org.readium.r2.navigator.epub.css.Color as CssColor
import org.readium.r2.navigator.html.HtmlDecorationTemplates
import org.readium.r2.navigator.html.toCss
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.ReadingProgression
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

    @Inject lateinit var fonts: FontStore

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
        navigator()?.let {
            // Un marcador, un resaltado o la cita de una nota, si se ha abierto el libro para verlos.
            val shown = book.lastLocator.takeIf { !book.savesPosition }
            bind(it, book)
            // Al girar o volver de otra pantalla, no: puede haber encima un panel o la búsqueda.
            if (savedInstanceState == null) {
                viewLifecycleOwner.lifecycleScope.launch {
                    // Antes, el navegador aún no tiene páginas a las que preguntar.
                    viewLifecycleOwner.withStarted {}
                    if (shown != null && book.preferences.scroll == true) {
                        it.awaitChapter(shown)
                        // Readium aún va a colocar la página.
                        delay(REFLOW_SETTLE_MS)
                        it.scrollBelowHeader(shown, book)
                    }
                    it.readFromHere()
                }
            }
        }
        recreateNavigatorOnResize(view, book)
        measureReading(book)
    }

    /** Cuenta como lectura mientras el libro está a la vista, salvo si se escucha: ese tiempo lo mide [TtsController]. */
    private fun measureReading(book: OpenBook) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    ttsController.session
                        .flatMapLatest { session ->
                            if (session?.bookId == book.bookId) session.navigator.playback.map { it.playWhenReady } else flowOf(false)
                        }
                        .distinctUntilChanged()
                        .collect { listening -> if (listening) book.readingMeter.suspend() else book.readingMeter.resume() }
                } finally {
                    book.readingMeter.suspend()
                }
            }
        }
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
            override fun onPageLoaded() {
                chapterLoads.tryEmit(Unit)
            }

            override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
                val previous = book.progress.value
                // Con otro total, es que se repaginó o cambió el capítulo: de eso se entera por la página del libro.
                if (!movedByVoice() && previous.chapterPages == totalPages && previous.chapterPage?.let { abs(it - pageIndex - 1) } == 1) {
                    book.readingMeter.onScreenTurned()
                    ttsController.sleepTimer.clearEnded()
                }
                book.progress.update { it.copy(chapterPage = pageIndex + 1, chapterPages = totalPages) }
                pageChanges.tryEmit(Unit)
            }
        },
        // ReaderScreen ya aplica las barras del sistema. Si Readium también las aplica, lo hace tras la
        // primera maquetación, el texto se repagina y la posición restaurada retrocede una página.
        configuration = EpubNavigatorFragment.Configuration().apply {
            shouldApplyInsetsPadding = false
            // Todas, y no solo la elegida, para poder cambiarla sin volver a abrir: el WebView carga solo la que usa.
            fonts.ids().forEach { id ->
                addFontFamilyDeclaration(FontFamily(id)) {
                    addFontFace {
                        addSource(FontStore.fontUrl(id))
                        // Es variable y tiene negrita propia. A las importadas se la imita el WebView, como la cursiva.
                        if (id == FontStore.NEWSREADER) setFontWeight(200..800)
                    }
                }
            }
            // Al 30 % de Readium los resaltados apenas se veían en los temas claros (docs/10, N-20). Afecta también a
            // la frase que lee la voz, que usa el mismo estilo.
            decorationTemplates = HtmlDecorationTemplates.defaultTemplates(alpha = HIGHLIGHT_ALPHA).apply {
                val plain = checkNotNull(this[Decoration.Style.Highlight::class])
                // El resultado de la búsqueda lleva además un borde: no se confunde con un resaltado.
                this[Decoration.Style.Highlight::class] = plain.copy(
                    element = { if (it.id.startsWith(FOUND_DECORATION_ID)) foundMark(it) else plain.element(it) },
                )
                this[LineRibbon::class] = LINE_RIBBON_TEMPLATE
            }
            selectionActionModeCallback = SelectionCallback(book)
            // Fijos para todos los temas: el azul de selección de Tinta azul (docs/08) con texto oscuro se lee sobre
            // cualquier fondo. Readium deja el color del texto, que en los temas oscuros es claro y no se leía.
            readiumCssRsProperties = RsProperties(
                selectionBackgroundColor = CssColor.Hex("#CFDDEC"),
                selectionTextColor = CssColor.Hex("#1F2733"),
            )
        },
    )

    /**
     * Sustituye el menú de selección de Android por la hoja propia (RF-SEL-001): el modo de acción queda vacío, así que
     * Android no muestra su barra, pero mantiene la selección y sus tiradores.
     */
    private inner class SelectionCallback(private val book: OpenBook) : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            book.tappedHighlight.value = null
            selectionEnd?.cancel()
            book.selecting.value = true
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = false

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem) = false

        override fun onDestroyActionMode(mode: ActionMode) {
            selectionEndedAt = SystemClock.uptimeMillis()
            // Si enseguida se abre otro, es la misma selección: la hoja no debe irse y volver a entrar.
            // Sin vista (al cerrar el lector) no hay nada que esperar: onDestroyView ya la dio por terminada.
            selectionEnd = viewLifecycleOwnerLiveData.value?.lifecycleScope?.launch {
                delay(SELECTION_REOPEN_MS)
                book.selecting.value = false
                book.draggingSelection.value = false
            }
        }
    }

    /** Fin aplazado de la selección; ver [SelectionCallback]. */
    private var selectionEnd: Job? = null

    private var dragEnd: Job? = null

    /**
     * Sigue el dedo sobre los tiradores: ni Readium ni la página dicen cuándo se sueltan. El WebView los dibuja en
     * ventanas propias, así que se escucha en ellas, sin quedarse con el toque.
     */
    @SuppressLint("ClickableViewAccessibility")
    private val handleTouches = View.OnTouchListener { _, event ->
        val book = boundBook
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                dragEnd?.cancel()
                book?.draggingSelection?.value = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (book != null) {
                dragEnd = viewLifecycleOwnerLiveData.value?.lifecycleScope?.launch {
                    // Con la selección ya definitiva: si no, la hoja saldría y se escondería al enterarse del último cambio.
                    navigator()?.let { readSelection(it, book) }
                    book.draggingSelection.value = false
                }
            }
        }
        false
    }

    /** Los tiradores aparecen poco después que la selección, y pueden cambiar: se llama mientras la haya. */
    private fun watchHandles() {
        WindowInspector.getGlobalWindowViews()
            .filter { (it.layoutParams as? WindowManager.LayoutParams)?.type in SUB_WINDOWS }
            .flatMap { root -> if (root is ViewGroup) root.descendants.toList() else listOf(root) }
            .filter { it !is ViewGroup }
            .forEach { it.setOnTouchListener(handleTouches) }
    }

    private suspend fun readSelection(navigator: EpubNavigatorFragment, book: OpenBook) {
        val selection = navigator.currentSelection()
        book.selectionText.value = selection?.locator?.text?.highlight.orEmpty()
        book.selectionArea.value = selection?.rect?.inWindow(navigator)
    }

    /** Avisa de cada capítulo cargado, también si es el mismo que se vuelve a cargar. */
    private val chapterLoads = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Avisa de cada página que se enseña; también si es la misma, recolocada. */
    private val pageChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Cuándo se quitó la última selección; ver el primer InputListener de [bind]. */
    private var selectionEndedAt = 0L

    /** Libro conectado a esta vista. No se usa [ReaderSession]: puede tener ya el libro de otro lector que se abre. */
    private var boundBook: OpenBook? = null

    override fun onDestroyView() {
        boundBook?.let {
            it.selectable = null
            it.pageStart = null
            it.onVisiblePage = null
            it.selecting.value = false
            it.draggingSelection.value = false
            // Al girar, el texto se reacomoda y el lugar del resaltado tocado ya no vale.
            it.tappedHighlight.value = null
            it.foundArea.value = null
        }
        boundBook = null
        super.onDestroyView()
    }

    private var tapEdge = ReaderSettings().tapEdge

    /** Conecta el navegador con la app: toques, posición, ajustes y teclas de volumen. */
    private fun bind(navigator: EpubNavigatorFragment, book: OpenBook) {
        boundBook = book
        book.selectable = navigator
        // Solo en paginado: en continuo, lo que sigue está debajo y se selecciona desplazando.
        book.selectionContinues = { book.preferences.scroll != true && navigator.selectionContinuesOnNextPage() }
        book.clampSelection = { if (book.preferences.scroll != true) navigator.clampSelectionToPage() }
        book.selectionMark = { navigator.textLocator(SELECTION_MARK_JS) }
        book.pageStart = { navigator.pageStart() }
        book.onVisiblePage = { bookmarks ->
            navigator.onVisiblePage(places(book, bookmarks), book.preferences.scroll == true, navigator.covered(book))
        }
        // En continuo, Readium también entrega el toque que quita la selección (allowScrollWhileSelecting), antes o
        // después de que Android la dé por terminada: ese toque solo la quita, no muestra ni oculta los controles.
        navigator.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean =
                book.selecting.value || SystemClock.uptimeMillis() - selectionEndedAt < SELECTION_TAP_MS
        })
        // Con la hoja de un resaltado abierta, tocar la página solo la cierra.
        navigator.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean = book.tappedHighlight.getAndUpdate { null } != null
        })
        // Va primero: al elegir una frase, un toque en los bordes tampoco debe pasar página.
        navigator.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                val pick = book.picking.value ?: return false
                viewLifecycleOwner.lifecycleScope.launch {
                    val point = navigator.pickedPoint(event.point, navigator.covered(book))
                    if (pick == SentencePick.BOOKMARK) {
                        val line = navigator.lineAt(point) ?: return@launch
                        // Dos toques seguidos no ponen dos.
                        if (book.picking.compareAndSet(pick, null)) book.pickedLines.emit(line)
                        return@launch
                    }
                    // Un toque sin texto debajo (una imagen) no elige nada: se sigue esperando.
                    val sentence = navigator.sentenceAt(point) ?: return@launch
                    book.picking.value = null
                    if (pick == SentencePick.LISTEN) {
                        ttsController.start(book.bookId, book.publication, sentence, book.readingMeter.joint)
                    } else {
                        repository.saveTtsPosition(book.bookId, sentence)
                    }
                }
                return true
            }
        })
        // Toques en los bordes y teclas de dirección cambian de página; un toque en el centro muestra u oculta
        // los controles (RF-LECT-004). El orden importa: el adaptador consume los toques de los bordes.
        // En continuo los bordes no cuentan (S-6): un toque sin querer saltaba de capítulo. Allí se desliza.
        val directional = DirectionalNavigationAdapter(
            object : OverflowableNavigator by navigator {
                override fun goForward(animated: Boolean): Boolean {
                    goForwardOrFinish(navigator, book)
                    return true
                }
            },
        )
        navigator.addInputListener(
            object : InputListener by directional {
                // No el del adaptador: mide los bordes sobre el texto, sin los márgenes que lo rodean.
                override fun onTap(event: TapEvent): Boolean {
                    val left = IntArray(2).also(navigator.publicationView::getLocationInWindow)[0]
                    return turnPageAt(left + event.point.x, navigator, book)
                }
            },
        )
        navigator.addInputListener(FinishSwipeListener(navigator, book))
        navigator.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean = book.centerTaps.tryEmit(Unit)

            // En paginado, deslizar hacia arriba abre el panel. En continuo no hay gesto libre: vertical desplaza el
            // texto y horizontal pasa de capítulo; allí se abre con "Aa".
            override fun onDrag(event: DragEvent): Boolean {
                if (event.type != DragEvent.Type.End || book.preferences.scroll == true) return false
                val threshold = SETTINGS_GESTURE_DP * resources.displayMetrics.density
                val (dx, dy) = event.offset.x to event.offset.y
                val opens = -dy > threshold && abs(dy) > GESTURE_DOMINANCE * abs(dx)
                return opens && book.settingsGestures.tryEmit(Unit)
            }
        })
        navigator.addDecorationListener(
            HIGHLIGHT_DECORATION_GROUP,
            object : DecorableNavigator.Listener {
                // Mientras se elige una frase, el toque es para elegirla.
                override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                    if (book.picking.value != null) return false
                    book.tappedHighlight.value = TappedHighlight(event.decoration.id, event.rect?.inWindow(navigator))
                    return true
                }
            },
        )
        boundNavigatorJob?.cancel()
        boundNavigatorJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Tras girar, la primera ubicación llega antes que el salto de vuelta al resultado: no es un paso de página.
                jumping = book.searchJump.value != null
                launch { followSpeech(navigator, book) }
                launch {
                    // Readium carga también los capítulos vecinos, pero solo deja preparar el que se ve.
                    merge(navigator.currentLocator.map { it.href }.distinctUntilChanged(), chapterLoads)
                        .collect {
                            launch { navigator.keepHandlesInPlace() }
                            launch { navigator.keepPagesWhole() }
                        }
                }
                launch {
                    book.selecting.collectLatest { selecting ->
                        book.selectionArea.value = null
                        if (!selecting) book.selectionText.value = null
                        if (selecting) {
                            if (book.preferences.scroll == true) navigator.allowScrollWhileSelecting() else navigator.lockPageWhileSelecting()
                        }
                        // shortcut: Readium no avisa de lo que se va seleccionando, así que se pregunta cada 300 ms
                        // mientras hay selección; si algún día lo avisa, usar ese aviso.
                        while (selecting) {
                            watchHandles()
                            readSelection(navigator, book)
                            delay(SELECTION_POLL_MS)
                        }
                    }
                }
                launch {
                    book.highlights.collect { list ->
                        val decorations = list.mapNotNull { highlight ->
                            repository.parseLocator(book.bookId, highlight.locatorJson)
                                ?.let { Decoration(highlight.id, it, Decoration.Style.Highlight(tint = highlight.color)) }
                        }
                        navigator.applyDecorations(decorations, HIGHLIGHT_DECORATION_GROUP)
                    }
                }
                launch {
                    combine(book.bookmarks, pageChanges.onStart { emit(Unit) }, book.headerBottom) { bookmarks, _, _ -> bookmarks }.collectLatest { bookmarks ->
                        // Otra vez al rato: una letra que tarda en cargar recoloca el texto sin que Readium avise.
                        repeat(2) {
                            book.onVisiblePage?.invoke(bookmarks)?.let { book.pageBookmarks.value = it }
                            delay(REFLOW_SETTLE_MS)
                        }
                    }
                }
                launch {
                    combine(book.bookmarks, settingsRepository.settings.map { it.scroll }.distinctUntilChanged()) { bookmarks, scroll ->
                        if (scroll) places(book, bookmarks).map { (id, place) -> Decoration(id, place, LineRibbon) } else emptyList()
                    }.collect { navigator.applyDecorations(it, BOOKMARK_DECORATION_GROUP) }
                }
                launch { book.jumpRequests.collect { jumpTo(navigator, book, it) } }
                launch {
                    val tints = settingsRepository.settings.map { it.theme.accent.toArgb() }.distinctUntilChanged()
                    combine(book.found, tints) { found, tint ->
                        listOfNotNull(found?.let { Decoration(it.foundId(), it, Decoration.Style.Highlight(tint)) })
                    }.collect { navigator.applyDecorations(it, FOUND_DECORATION_GROUP) }
                }
                launch { book.searchJump.collectLatest { if (it != null) jumpToFound(navigator, book, it) } }
                // Al irse la hoja de una selección o de un resaltado, con el foco de TalkBack en ella.
                launch {
                    combine(book.selecting, book.tappedHighlight) { selecting, tapped -> selecting || tapped != null }
                        .distinctUntilChanged().drop(1).collect { open -> if (!open) navigator.readFromHere() }
                }
                launch { book.pickToggled.collect { navigator.readFromHere() } }
                launch { book.searchClosed.collect { navigator.readFromHere(book.found.value.takeIf { book.searchJump.value?.isHit == true }) } }
                launch {
                    book.covered.collect {
                        view?.importantForAccessibility =
                            if (it) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    }
                }
                launch { book.marginTaps.collect { onMarginTap(it, navigator, book) } }
                launch { book.continueSelection.collectLatest { if (it) continueOnNextPage(navigator, book) } }
                launch {
                    book.listenRequests.collect {
                        if (ttsController.session.value?.bookId == book.bookId) {
                            ttsController.togglePlayPause()
                        } else {
                            ttsController.start(book.bookId, book.publication, listeningStart(navigator, book), book.readingMeter.joint)
                        }
                    }
                }
                launch {
                    navigator.currentLocator.collect { locator ->
                        book.lastLocator = locator
                        // Girar o cambiar la letra también recoloca el libro: solo cuenta que el resultado ya no se vea.
                        val jump = book.searchJump.value
                        if (jump != null && !jumping && !(jump.isHit && navigator.foundArea(book) != null)) {
                            // Mientras se miraba pudo tocarse otro resultado.
                            if (!jumping && book.searchJump.value === jump) book.leaveFound()
                        }
                        // Otro capítulo, un salto o el modo continuo: onPageChanged solo ve las pantallas de un mismo capítulo.
                        val page = locator.locations.position
                        if (!movedByVoice() && page != null && page != book.progress.value.bookPage) ttsController.sleepTimer.clearEnded()
                        book.progress.update {
                            it.copy(
                                totalProgression = locator.locations.totalProgression ?: it.totalProgression,
                                bookPage = locator.locations.position ?: it.bookPage,
                                chapterTitle = locator.title ?: it.chapterTitle,
                            )
                        }
                        if (movedByVoice()) book.readingMeter.onJump()
                        book.readingMeter.onMoved(locator.locations.position)
                        // Mirar un resultado no mueve la página de lectura; seguir leyendo desde él, sí.
                        if (book.savesPosition && book.searchJump.value?.isHit != true) repository.savePosition(book.bookId, locator)
                    }
                }
                val host = activity as? VolumeKeyHost
                try {
                    settingsRepository.settings.collect { settings ->
                        accentTint = settings.theme.accent.toArgb()
                        tapEdge = settings.tapEdge
                        val preferences = settings.toEpubPreferences()
                        val changed = preferences != book.preferences
                        // RF-LECT-009: el panel no hace perder la posición. Tras repaginar, Readium conserva la fracción
                        // de la página, que apunta a otro texto; se ancla al primer texto visible
                        // o, si solo hay una imagen, a su elemento.
                        val anchor = if (changed) {
                            navigator.pageAnchor(book) ?: navigator.firstVisibleElementLocator() ?: book.lastLocator
                        } else {
                            null
                        }
                        book.preferences = preferences
                        navigator.submitPreferences(preferences)
                        // Los scripts del WebView se ejecutan en orden: esto se aplica después de la repaginación.
                        anchor?.let {
                            // shortcut: espera fija a que Readium repagine; cambiar si Readium expone un aviso de fin de maquetación.
                            delay(REFLOW_SETTLE_MS)
                            navigator.go(it, false)
                        }
                        host?.volumeKeyHandler = if (settings.volumeKeys) {
                            { forward ->
                                when {
                                    book.searchOpen.value -> Unit
                                    forward -> goForwardOrFinish(navigator, book)
                                    else -> navigator.goBackward(false)
                                }
                            }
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

    /** Pasa de página si [x], medido en la ventana, cae en un borde (docs/08, M-29). */
    private fun turnPageAt(x: Float, navigator: EpubNavigatorFragment, book: OpenBook): Boolean {
        if (book.preferences.scroll == true) return false
        val width = requireView().rootView.width
        val toRight = when {
            x <= width * tapEdge -> false
            x >= width * (1 - tapEdge) -> true
            else -> return false
        }
        val rtl = navigator.overflow.value.readingProgression == ReadingProgression.RTL
        if (toRight != rtl) goForwardOrFinish(navigator, book) else navigator.goBackward()
        return true
    }

    /** El margen lateral queda fuera del navegador: un toque ahí cuenta como los del texto. */
    private fun onMarginTap(x: Float, navigator: EpubNavigatorFragment, book: OpenBook) {
        if (book.selecting.value || book.picking.value != null) return
        if (book.tappedHighlight.getAndUpdate { null } != null) return
        if (!turnPageAt(x, navigator, book)) book.centerTaps.tryEmit(Unit)
    }

    /** Toques y teclas: pasa de página o, si ya se está al final del libro, lo da por terminado. */
    private fun goForwardOrFinish(navigator: EpubNavigatorFragment, book: OpenBook) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (isAtEnd(navigator, book)) book.finishRequests.tryEmit(Unit) else navigator.goForward(false)
        }
    }

    private suspend fun isAtEnd(navigator: EpubNavigatorFragment, book: OpenBook): Boolean {
        val last = book.publication.readingOrder.last().url()
        if (!navigator.currentLocator.value.href.isEquivalent(last)) return false
        return navigator.evaluateJavascript(if (book.preferences.scroll == true) SCROLL_AT_END_JS else PAGE_AT_END_JS) == "true"
    }

    /** Deslizar para avanzar estando ya al final. Se mira al empezar el gesto: al acabarlo, la página ya ha cambiado. */
    private inner class FinishSwipeListener(
        private val navigator: EpubNavigatorFragment,
        private val book: OpenBook,
    ) : InputListener {
        private var startedAtEnd: Deferred<Boolean>? = null

        override fun onDrag(event: DragEvent): Boolean {
            when (event.type) {
                DragEvent.Type.Start -> startedAtEnd = viewLifecycleOwner.lifecycleScope.async { isAtEnd(navigator, book) }
                DragEvent.Type.Move -> Unit
                DragEvent.Type.End -> {
                    val atEnd = startedAtEnd ?: return false
                    startedAtEnd = null
                    if (isForward(event)) {
                        viewLifecycleOwner.lifecycleScope.launch { if (atEnd.await()) book.finishRequests.tryEmit(Unit) }
                    }
                }
            }
            return false
        }

        private fun isForward(event: DragEvent): Boolean {
            val (dx, dy) = event.offset.x to event.offset.y
            val rtl = navigator.overflow.value.readingProgression == ReadingProgression.RTL
            val sideways = if (rtl) dx else -dx
            // En continuo se avanza hacia arriba (texto) o hacia un lado (capítulo).
            return isSwipe(sideways, dy) || (book.preferences.scroll == true && isSwipe(-dy, dx))
        }

        private fun isSwipe(forward: Float, across: Float): Boolean =
            forward > FINISH_GESTURE_DP * resources.displayMetrics.density && forward > GESTURE_DOMINANCE * abs(across)
    }

    private var boundNavigatorJob: Job? = null

    /** Color del tema para la frase que lee la voz y la marca de dónde se quedó. */
    private var accentTint = 0

    /** Si la marca está a la vista, se sigue desde su frase; si no, desde el primer párrafo visible. */
    private suspend fun listeningStart(navigator: EpubNavigatorFragment, book: OpenBook): Locator? {
        if (navigator.evaluateJavascript(MARK_VISIBLE_JS) == "true") {
            repository.observeTtsPosition(book.bookId).first()?.let { return it }
        }
        return navigator.firstVisibleElementLocator()?.copy(text = Locator.Text())
    }

    /** Durante un salto desde el índice, la voz aún va por el párrafo antiguo: no debe arrastrar la página de vuelta. */
    private var jumping = false

    /** Cuándo pidió la voz su última página: llega con retraso, también recién pausada, y no es una página leída. */
    private var followedAt = 0L

    private fun movedByVoice() = SystemClock.uptimeMillis() - followedAt < FOLLOW_INTERVAL_MS

    /** RF-LECT-002. Si se está escuchando el libro, la voz va también al punto elegido. */
    private suspend fun jumpTo(navigator: EpubNavigatorFragment, book: OpenBook, target: Locator) {
        jumping = true
        book.readingMeter.onJump()
        try {
            val speech = ttsController.session.value?.takeIf { it.bookId == book.bookId }
            // Si se escucha, la voz coloca su frase (followSpeech) y abajo se busca el primer texto visible.
            if (speech == null) navigator.goBelowHeader(target, book) else navigator.go(target, false)
            navigator.readFromHere(target)
            if (speech == null) return
            withTimeoutOrNull(CHAPTER_LOAD_TIMEOUT_MS) { navigator.currentLocator.first { it.href == target.href } } ?: return
            delay(REFLOW_SETTLE_MS)
            val chapterStart = navigator.firstVisibleElementLocator()?.copy(text = Locator.Text()) ?: return
            // Si la voz estaba en pausa, sigue en pausa.
            val play = speech.navigator.playback.value.playWhenReady
            ttsController.start(book.bookId, book.publication, chapterStart, book.readingMeter.joint, play)
        } finally {
            jumping = false
        }
    }

    /** Salto de la búsqueda (docs/14, MA-5): marca el resultado, lo deja a la vista y apunta dónde quedó. */
    private suspend fun jumpToFound(navigator: EpubNavigatorFragment, book: OpenBook, jump: SearchJump) {
        val target = jump.target
        jumping = true
        book.readingMeter.onJump()
        try {
            if (!jump.isHit || !navigator.currentLocator.value.href.isEquivalent(target.href)) navigator.go(target, false)
            if (jump.isHit) {
                navigator.awaitChapter(target)
                val exact = navigator.exactText(jump) ?: target
                book.found.value = exact
                // En continuo, a un tercio de la pantalla: la cabecera no lo tapa y se lee también lo de antes.
                val placed = book.preferences.scroll == true && navigator.scrollBelow(exact, navigator.publicationView.height / 3)
                if (!placed) navigator.go(exact, false)
                measureFound(navigator, book)
            }
            if (jump.read) navigator.readFromHere(book.found.value ?: target)
            // Recién pausada, la voz aún puede pedir su página.
            delay(FOLLOW_INTERVAL_MS)
        } finally {
            jumping = false
        }
    }

    /** El resultado de [jump] tal como está escrito en la página (ver [FOUND_TEXT_JS]); null si no se encuentra. */
    private suspend fun EpubNavigatorFragment.exactText(jump: SearchJump): Locator? {
        val quote = jump.target.text.run { JSONArray(listOf(before.orEmpty(), highlight, after.orEmpty())) }
        return textLocator("($FOUND_TEXT_JS)(...$quote, ${jump.repeats})")
    }

    /** Espera a que el resultado esté dibujado; si no está en la página que se ve, no hay nada que apartar. */
    private suspend fun measureFound(navigator: EpubNavigatorFragment, book: OpenBook) {
        repeat(FOUND_DRAWN_TRIES) {
            delay(FOUND_DRAWN_POLL_MS)
            val area = navigator.foundArea(book)
            if (area != null) {
                book.foundArea.value = area.inWindow(navigator)
                return
            }
        }
    }

    /** Recuadro del resultado en la página que se ve; null si no está en ella. */
    private suspend fun EpubNavigatorFragment.foundArea(book: OpenBook): RectF? {
        val id = book.found.value?.foundId() ?: return null
        val sides = JSONTokener(evaluateJavascript("($FOUND_AREA_JS)('$id')") ?: "null").nextValue() as? JSONArray ?: return null
        val (left, top, right, bottom) = List(4) { sides.getDouble(it).toFloat() }
        return RectF(left, top, right, bottom)
    }

    /** Frase bajo el toque. */
    private suspend fun EpubNavigatorFragment.sentenceAt(point: PointF): Locator? =
        textLocator("($SENTENCE_AT_JS)(${point.x}, ${point.y})")

    /** Texto al que volver tras repaginar (ver [PAGE_ANCHOR_JS]). */
    private suspend fun EpubNavigatorFragment.pageAnchor(book: OpenBook): Locator? =
        textLocator("($PAGE_ANCHOR_JS)(${book.preferences.scroll == true})")

    /** Texto que devuelve [script] (ver [MARK_JS]), con el selector CSS de su párrafo, que Readium necesita para localizarlo. */
    private suspend fun EpubNavigatorFragment.textLocator(script: String): Locator? {
        val result = evaluateJavascript(script) ?: return null
        val found = JSONTokener(result).nextValue() as? JSONObject ?: return null
        return currentLocator.value.copy(
            locations = Locator.Locations(otherLocations = mapOf("cssSelector" to found.getString("selector"))),
            text = Locator.Text(
                before = found.getString("before"),
                highlight = found.getString("text"),
                after = found.optString("after").ifEmpty { null },
            ),
        )
    }

    /**
     * RF-TTS-005: resalta la frase que se lee y pasa de página para mantenerla visible. Sin lectura en curso,
     * subraya la marca "dónde me quedé". El seguimiento se limita a
     * una vez por segundo, como recomienda Readium, para no saturar el WebView.
     */
    private suspend fun followSpeech(navigator: EpubNavigatorFragment, book: OpenBook) = coroutineScope {
        val utterances = ttsController.session
            .flatMapLatest { session ->
                if (session?.bookId == book.bookId) {
                    session.navigator.location.map { it.utteranceLocator to Decoration.Style.Highlight(tint = accentTint) }
                } else {
                    repository.observeTtsPosition(book.bookId)
                        .map { last -> last?.let { it to Decoration.Style.Underline(tint = accentTint) } }
                }
            }
            .distinctUntilChanged()
        launch {
            utterances.collect { mark ->
                val decorations = mark
                    ?.let { (locator, style) -> listOf(Decoration(TTS_DECORATION_ID, locator, style)) }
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
                .collect { locator -> 
                    if (locator != null && !jumping) {
                        followedAt = SystemClock.uptimeMillis()
                        if (!navigator.scrollBelowHeader(locator, book)) navigator.go(locator, false)
                    }
                }
        }
    }

    /**
     * En continuo, `go` pone la frase leída arriba del todo, donde la taparía la cabecera si está a la vista. Se salta con la
     * misma función de Readium y se descuenta la cabecera en la misma orden: `go` desplaza más tarde y desharía el ajuste.
     * False si no hace falta o si la frase no está en el capítulo a la vista: entonces, `go`.
     */
    private suspend fun EpubNavigatorFragment.scrollBelowHeader(locator: Locator, book: OpenBook): Boolean {
        val covered = covered(book)
        return book.preferences.scroll == true && covered > 0 && scrollBelow(locator, covered)
    }

    /** Lo que tapa la cabecera de la página, en píxeles. */
    private fun EpubNavigatorFragment.covered(book: OpenBook): Int {
        val top = IntArray(2).also { (view ?: return 0).getLocationInWindow(it) }[1]
        return (book.headerBottom.value - top).coerceAtLeast(0)
    }

    private fun places(book: OpenBook, bookmarks: List<BookmarkEntity>): List<Pair<String, Locator>> =
        bookmarks.mapNotNull { mark -> repository.parseLocator(book.bookId, mark.locatorJson)?.let { mark.id to it } }

    /** Salta a [target] sin que en continuo lo tape la cabecera, también si está en otro capítulo. */
    private suspend fun EpubNavigatorFragment.goBelowHeader(target: Locator, book: OpenBook) {
        if (scrollBelowHeader(target, book)) return
        go(target, false)
        if (book.preferences.scroll != true) return
        awaitChapter(target)
        scrollBelowHeader(target, book)
    }

    private suspend fun EpubNavigatorFragment.awaitChapter(target: Locator) {
        withTimeoutOrNull(CHAPTER_LOAD_TIMEOUT_MS) {
            currentLocator.first { it.href.isEquivalent(target.href) }
            // Recién girada la pantalla, la página aún no existe y Readium descartaría el salto.
            while (evaluateJavascript("1") == null) delay(FOUND_DRAWN_POLL_MS)
        }
    }

    private suspend fun EpubNavigatorFragment.scrollBelow(locator: Locator, covered: Int): Boolean =
        currentLocator.value.href.isEquivalent(locator.href) &&
            evaluateJavascript("($SCROLL_BELOW_JS)(${locator.toJSON()}, $covered / devicePixelRatio)") == "true"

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

    /**
     * Tras resaltar hasta el final de la página (S-2): si el usuario pasa a la siguiente, se selecciona su primera
     * palabra para que siga arrastrando. Cualquier otra cosa (volver, saltar, esperar demasiado) lo cancela.
     */
    private suspend fun continueOnNextPage(navigator: EpubNavigatorFragment, book: OpenBook) {
        try {
            val start = navigator.currentLocator.value
            val next = withTimeoutOrNull(CONTINUE_WINDOW_MS) { navigator.currentLocator.first { it != start } } ?: return
            val before = start.locations.progression ?: return
            val after = next.locations.progression ?: return
            if (next.href != start.href || after <= before || book.selecting.value) return
            // La página nueva tiene que estar quieta antes de buscar su primera palabra.
            delay(REFLOW_SETTLE_MS)
            // Si en ese rato el usuario ya seleccionó o pasó otra página, no se le encima la pulsación.
            if (book.selecting.value || navigator.currentLocator.value != next) return
            // Sin cancelar a medias: el WebView se quedaría con el dedo "puesto" y la selección trabada.
            withContext(NonCancellable) { navigator.longPressFirstWord() }
        } finally {
            // Al final y no antes: el cambio lo recibe collectLatest, que cancelaría esta espera.
            book.continueSelection.value = false
        }
    }

    internal companion object {
        const val NAVIGATOR_TAG = "EpubNavigatorFragment"
        const val SETTINGS_GESTURE_DP = 80
        const val GESTURE_DOMINANCE = 1.5f
        const val FINISH_GESTURE_DP = 40

        /** Si no queda otra página a la derecha (o a la izquierda, de derecha a izquierda). Media página de margen por el redondeo. */
        const val PAGE_AT_END_JS = "Math.abs(scrollX) + innerWidth * 1.5 > document.documentElement.scrollWidth"
        const val SCROLL_AT_END_JS = "scrollY + innerHeight + 8 > document.documentElement.scrollHeight"
        const val REFLOW_SETTLE_MS = 400L
        const val SELECTION_TAP_MS = 500L

        /** Entre cerrar y abrir el modo al soltar un tirador pasan unos 2 ms en Android 17; sobra margen. */
        const val SELECTION_REOPEN_MS = 100L
        val SUB_WINDOWS = WindowManager.LayoutParams.FIRST_SUB_WINDOW..WindowManager.LayoutParams.LAST_SUB_WINDOW
        const val CONTINUE_WINDOW_MS = 30_000L
        const val TTS_DECORATION_ID = "tts-utterance"
        const val TTS_DECORATION_GROUP = "tts"
        const val HIGHLIGHT_DECORATION_GROUP = "highlights"
        const val BOOKMARK_DECORATION_GROUP = "bookmarks"
        const val FOUND_DECORATION_ID = "found"
        const val FOUND_DECORATION_GROUP = "found"
        const val FOUND_DRAWN_POLL_MS = 100L
        const val FOUND_DRAWN_TRIES = 30
        const val SELECTION_POLL_MS = 300L
        const val FOLLOW_INTERVAL_MS = 1_000L
        const val CHAPTER_LOAD_TIMEOUT_MS = 5_000L

        /** Párrafo que contiene un nodo de texto, o null. */
        const val PARAGRAPH_JS = """function(node) {
            return node.parentElement.closest(
                'p,li,h1,h2,h3,h4,h5,h6,blockquote,pre,dt,dd,td,th,figcaption,div,section,article,aside');
        }"""

        /** Ruta CSS de un elemento. */
        const val PATH_JS = """function(element) {
            const path = [];
            for (; element !== document.body; element = element.parentElement) {
                path.unshift(':nth-child(' + (Array.from(element.parentElement.children).indexOf(element) + 1) + ')');
            }
            return ['body'].concat(path).join(' > ');
        }"""

        /**
         * Primer texto visible, con la forma de [MARK_JS]. Volver al inicio de su párrafo retrocedía una página si empezaba
         * en la anterior. Se conserva el mismo mientras el lector no se mueva (siga en la página o, en continuo, en la primera
         * línea): tras repaginar puede quedar a mitad de la página o de la línea, y con cada ajuste se retrocedería otro poco.
         */
        const val PAGE_ANCHOR_JS = """function(scroll) {
            const character = document.createRange();
            let at = window.atrilAnchor;
            if (at) {
                character.setStart(at[0], at[1]);
                character.setEnd(at[0], at[1] + 1);
                const box = character.getBoundingClientRect();
                if (scroll ? Math.abs(box.top) > box.height : box.right <= 0 || box.left >= innerWidth) at = null;
            }
            at = at || ($FIRST_CHARACTER_JS)();
            const element = at && ($PARAGRAPH_JS)(at[0]);
            if (!element) return null;
            window.atrilAnchor = at;
            character.setStart(element, 0);
            character.setEnd(at[0], at[1]);
            const start = character.toString().length;
            const full = element.textContent;
            return { selector: ($PATH_JS)(element), before: full.slice(Math.max(0, start - 50), start), text: full.slice(start, start + 50) };
        }"""

        /**
         * Lleva el texto de un locator a covered píxeles del borde de arriba; false si no está. Al final del capítulo ya no
         * se puede subir más y restarlos dejaría el texto fuera por abajo: el hueco de ese alto, solo mientras se calcula, lo evita.
         */
        const val SCROLL_BELOW_JS = """function(locator, covered) {
            const style = document.body.style;
            const padding = style.getPropertyValue('padding-bottom'), priority = style.getPropertyPriority('padding-bottom');
            const room = parseFloat(getComputedStyle(document.body).paddingBottom) + covered;
            style.setProperty('padding-bottom', room + 'px', 'important');
            const found = readium.scrollToLocator(locator);
            if (found) document.scrollingElement.scrollTop -= covered;
            style.setProperty('padding-bottom', padding, priority);
            return found;
        }"""

        /**
         * Texto desde un punto (node, offset) y la ruta CSS de su párrafo, o null. Sin final, la frase entera que contiene
         * el punto; con final (endNode, endOffset), desde el punto hasta ahí sin pasar del final de esa frase: la marca
         * puesta desde la selección. Los espacios se unifican antes de separar frases, igual que hace Readium para la voz.
         * [before] lleva lo anterior de la frase y 50 caracteres más: con él la voz encuentra la frase de una marca que
         * empieza a mitad (containsMark).
         * shortcut: la ruta es por posición (nth-child); si el XHTML del libro es irregular, Readium puede interpretarlo
         * de otra forma y empezar al inicio del capítulo. Buscar por texto si ocurre con libros reales.
         */
        const val MARK_JS = """function(node, offset, endNode, endOffset) {
            if (!node || node.nodeType !== Node.TEXT_NODE || !node.textContent.trim()) return null;
            const element = ($PARAGRAPH_JS)(node);
            if (!element) return null;
            const clean = text => text.replace(/\s+/g, ' ').trimStart();
            const upTo = (n, o) => {
                const range = document.createRange();
                range.setStart(element, 0);
                range.setEnd(n, o);
                return clean(range.toString()).length;
            };
            const full = clean(element.textContent);
            let at = upTo(node, offset);
            if (endNode) while (at < full.length && /\s/.test(full[at])) at++;
            at = Math.min(at, full.trimEnd().length - 1);
            const sentences = new Intl.Segmenter(document.documentElement.lang || undefined, { granularity: 'sentence' });
            const sentence = sentences.segment(full).containing(at);
            let start = endNode ? at : sentence.index;
            let end = sentence.index + sentence.segment.length;
            if (endNode) end = Math.min(end, upTo(endNode, endOffset));
            while (start < end && /\s/.test(full[start])) start++;
            while (end > start && /\s/.test(full[end - 1])) end--;
            if (start >= end) return null;
            return {
                selector: ($PATH_JS)(element),
                before: full.slice(Math.max(0, sentence.index - 50), start),
                text: full.slice(start, end),
            };
        }"""

        /** La frase en un punto, en píxeles físicos, como los da TapEvent. */
        const val SENTENCE_AT_JS = """function(x, y) {
            const ratio = window.devicePixelRatio;
            const caret = document.caretRangeFromPoint(x / ratio, y / ratio);
            return caret ? ($MARK_JS)(caret.startContainer, caret.startOffset) : null;
        }"""

        /**
         * La marca desde la selección (D-TTS-4): lo elegido, sin pasar del final de la frase donde empieza. Si la selección
         * empieza entre elementos o en el hueco entre dos párrafos, cuenta desde el primer texto que sigue.
         */
        const val SELECTION_MARK_JS = """(function () {
            const selection = window.getSelection();
            if (!selection || !selection.rangeCount || selection.isCollapsed) return null;
            const range = selection.getRangeAt(0);
            let node = range.startContainer, offset = range.startOffset;
            if (node.nodeType !== Node.TEXT_NODE) {
                node = node.childNodes[offset] || node;
                offset = 0;
            }
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
            walker.currentNode = node;
            while (node && (node.nodeType !== Node.TEXT_NODE || !node.textContent.slice(offset).trim())) {
                node = walker.nextNode();
                offset = 0;
            }
            if (!node || !range.intersectsNode(node)) return null;
            return ($MARK_JS)(node, offset, range.endContainer, range.endOffset);
        })()"""

        /**
         * Lo que dio el buscador, con la forma de [MARK_JS] y lo que le sigue. Readium busca en el texto sin guiones ocultos y
         * con los espacios arreglados, y al saltar compara con el de la página: podía elegir otra aparición cercana. Aquí se
         * comparan los dos sin nada de eso; si el pasaje se repite entero, como en un estribillo, se saltan los repeats primeros.
         */
        const val FOUND_TEXT_JS = """function(before, text, after, repeats) {
            const skipped = /[\s\u00ad\u200b]/, tight = part => part.replace(/[\s\u00ad\u200b]+/g, '');
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT), nodes = [], starts = [];
            let page = '';
            while (walker.nextNode()) {
                nodes.push(walker.currentNode);
                starts.push(page.length);
                page += tight(walker.currentNode.data);
            }
            const lead = tight(before), word = tight(text), passage = lead + word + tight(after);
            let found = -1;
            for (let at = page.indexOf(passage); at >= 0 && repeats >= 0; at = page.indexOf(passage, at + 1), repeats--) found = at;
            if (found < 0 || !word) return null;
            const place = at => {
                let index = starts.length - 1;
                while (starts[index] > at) index--;
                const data = nodes[index].data;
                let offset = 0;
                for (let left = at - starts[index]; left > 0 || skipped.test(data[offset]); offset++) if (!skipped.test(data[offset])) left--;
                return [nodes[index], offset];
            };
            const [first, start] = place(found + lead.length), [last, end] = place(found + lead.length + word.length - 1);
            const range = document.createRange();
            range.setStart(first, start);
            range.setEnd(last, end + 1);
            // Una frase puede empezar en un párrafo y acabar en otro.
            let root = ($PARAGRAPH_JS)(first) || document.body;
            if (!root.contains(last)) root = range.commonAncestorContainer;
            const around = document.createRange();
            around.selectNodeContents(root);
            around.setEnd(first, start);
            const previous = around.toString();
            around.selectNodeContents(root);
            around.setStart(last, end + 1);
            return {
                selector: ($PATH_JS)(root),
                before: previous.slice(-200),
                text: range.toString(),
                after: around.toString().slice(0, 200),
            };
        }"""

        /** Lo que ocupa en la página visible la marca del resultado id, en píxeles físicos, o null. Si va en dos renglones, los dos. */
        const val FOUND_AREA_JS = """function(id) {
            const boxes = [...document.querySelectorAll('[data-found="' + id + '"]')].map(e => e.getBoundingClientRect())
                .filter(r => r.width > 0 && r.right > 0 && r.left < innerWidth && r.bottom > 0 && r.top < innerHeight);
            if (!boxes.length) return null;
            const side = (pick, name) => pick(...boxes.map(r => r[name])) * devicePixelRatio;
            return [side(Math.min, 'left'), side(Math.min, 'top'), side(Math.max, 'right'), side(Math.max, 'bottom')];
        }"""

        /** Si el subrayado de la marca cae en la página visible. Readium lo dibuja en un contenedor con el nombre del grupo. */
        const val MARK_VISIBLE_JS = """[...document.querySelectorAll('[data-group="$TTS_DECORATION_GROUP"] *')].some(e => {
            const r = e.getBoundingClientRect();
            return r.width > 0 && r.right > 0 && r.left < innerWidth && r.bottom > 0 && r.top < innerHeight;
        })"""
    }
}

/** Distinto en cada resultado: al pasar al siguiente, la marca anterior aún puede estar dibujada. */
private fun Locator.foundId() = "${ReaderFragment.FOUND_DECORATION_ID}-${hashCode()}"

/** Como en la maqueta: fondo suave y borde del color del tema. */
private fun foundMark(decoration: Decoration): String {
    val tint = (decoration.style as Decoration.Style.Tinted).tint
    return """<div data-found="${decoration.id}" style="background-color: ${tint.toCss(0.18)} !important; outline: 2px solid ${tint.toCss()}; border-radius: 2px"/>"""
}

/** De las coordenadas del navegador a las de la ventana, que son las que usa Compose. */
private fun RectF.inWindow(navigator: Fragment): RectF? {
    // El WebView puede contestar cuando su lector ya se cerró.
    val origin = IntArray(2).also { (navigator.view ?: return null).getLocationInWindow(it) }
    return RectF(this).apply { offset(origin[0].toFloat(), origin[1].toFloat()) }
}
