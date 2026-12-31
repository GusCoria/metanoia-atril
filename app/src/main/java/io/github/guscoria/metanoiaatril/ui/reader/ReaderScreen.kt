package io.github.guscoria.metanoiaatril.ui.reader

import android.content.pm.ActivityInfo
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.compose.AndroidFragment
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.reading.SessionMeter
import io.github.guscoria.metanoiaatril.data.settings.ReaderOrientation
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.tts.SleepLimit
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.folder.FolderPrompt
import io.github.guscoria.metanoiaatril.ui.spokenTime
import io.github.guscoria.metanoiaatril.ui.theme.birdTint
import io.github.guscoria.metanoiaatril.ui.theme.textScale
import io.github.guscoria.metanoiaatril.ui.theme.widthOf
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.readium.r2.shared.publication.Link

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onNewNote: (String) -> Unit,
    onOpenVoices: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenDictionaries: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    when (val current = state) {
        ReaderUiState.Loading -> Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        // El fragmento solo se crea cuando la publicación ya está en ReaderSession.
        is ReaderUiState.Ready -> settings?.let {
            val listenState by viewModel.listenState.collectAsStateWithLifecycle()
            val sleepLimit by viewModel.sleepLimit.collectAsStateWithLifecycle()
            val listeningMeter by viewModel.listeningMeter.collectAsStateWithLifecycle()
            val sleepTimerEnded by viewModel.sleepTimerEnded.collectAsStateWithLifecycle()
            val hasMark by viewModel.hasMark.collectAsStateWithLifecycle()
            val search by viewModel.search.collectAsStateWithLifecycle()
            val wholeWord by viewModel.wholeWord.collectAsStateWithLifecycle()
            val searchOpen by current.searchOpen.collectAsStateWithLifecycle()
            val foundArea by current.foundArea.collectAsStateWithLifecycle()
            var barHeight by remember { mutableIntStateOf(0) }
            ReaderContent(
                state = current,
                settings = it,
                onSettingsChange = viewModel::updateSettings,
                listen = ListenControls(
                    state = listenState,
                    onListen = viewModel::onListen,
                    onStop = viewModel::stopListening,
                    onPrevious = viewModel::previousSentence,
                    onNext = viewModel::nextSentence,
                    sleepLimit = sleepLimit,
                    onSleepLimit = viewModel::setSleepLimit,
                    customSleepMinutes = it.sleepMinutes,
                    onCustomSleep = viewModel::setCustomSleep,
                    onPick = viewModel::pickSentence,
                    onGoToMark = viewModel::goToMark.takeIf { hasMark },
                ),
                search = SearchControls(
                    search = search,
                    open = searchOpen,
                    foundArea = foundArea,
                    wholeWord = wholeWord,
                    onOpen = viewModel::openSearch,
                    onClose = viewModel::closeSearch,
                    onSearch = viewModel::search,
                    onWholeWord = viewModel::setWholeWord,
                    onHit = viewModel::openHit,
                    onReturn = viewModel::returnFromSearch,
                    onEnd = viewModel::endSearch,
                    onFoundSeen = viewModel::onFoundSeen,
                ),
                listeningMeter = listeningMeter,
                sleepTimerEnded = sleepTimerEnded,
                onMarginTap = viewModel::onMarginTap,
                onHeader = viewModel::onHeader,
                onCovered = viewModel::onCovered,
                onChapter = viewModel::goToChapter,
                onPosition = viewModel::goToPosition,
                onBookmark = viewModel::toggleBookmark,
                onPlace = viewModel::goToPlace,
                onRemoveMark = viewModel::removeMark,
                onBar = { height -> barHeight = height },
                onNewNote = { viewModel.createChapterNote(onNewNote) },
                onOpenVoices = onOpenVoices,
                onOpenFonts = onOpenFonts,
                onBack = onBack,
            )
            val selecting by current.selecting.collectAsStateWithLifecycle()
            SelectionLayer(viewModel, current, selecting, showMark = it.markOnSelection, barHeight, onOpenNote, onOpenDictionaries)
            val editedBookmark by viewModel.editedBookmark.collectAsStateWithLifecycle()
            editedBookmark?.let { mark -> BookmarkSheet(mark, onSave = viewModel::saveBookmark, onDismiss = { viewModel.editBookmark(null) }) }
            val justFinished by viewModel.justFinished.collectAsStateWithLifecycle()
            if (justFinished) FinishedNotice(viewModel::onFinishedNoticeClosed)
            val problem by viewModel.ttsProblem.collectAsStateWithLifecycle()
            problem?.let { TtsProblemDialog(it, current.language, viewModel::dismissTtsProblem) }
        }
        is ReaderUiState.Error -> Surface(Modifier.fillMaxSize()) { ReaderErrorMessage(current.reason, onBack) }
        is ReaderUiState.NoFile -> MissingFileScreen(current, viewModel::useFile, viewModel::onFileFailureClosed, onBack)
        is ReaderUiState.NoFolder -> FolderPrompt(current.folder, hiltViewModel(), onReady = viewModel::reopen, onDismiss = onBack)
    }
}

/** Aviso con Deshacer tras marcar el libro como terminado (docs/03, §1.1). */
@Composable
private fun FinishedNotice(onClosed: (undo: Boolean) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val message = stringResource(R.string.reader_finished)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(Unit) {
        onClosed(snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed)
    }
    // En horizontal no hay sitio para el ave sin tapar el texto.
    val showBird = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } >= 480.dp
    Box(Modifier.fillMaxSize().windowInsetsPadding(fixedNavigationBars()).padding(bottom = footerHeight())) {
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            if (showBird) {
                Image(
                    painterResource(R.drawable.ave_cuervo),
                    contentDescription = null,
                    modifier = Modifier.width(140.dp),
                    colorFilter = ColorFilter.colorMatrix(MaterialTheme.colorScheme.birdTint()),
                )
            }
            SnackbarHost(snackbar) { ReaderSnackbar(it) }
        }
    }
}

/** Hoja abierta sobre el libro: solo una a la vez. */
private enum class ReaderPanel { SETTINGS, TOC, SLEEP, MARK }

@Composable
private fun ReaderContent(
    state: ReaderUiState.Ready,
    settings: ReaderSettings,
    onSettingsChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    listen: ListenControls,
    search: SearchControls,
    listeningMeter: SessionMeter?,
    sleepTimerEnded: Boolean,
    onMarginTap: (Float) -> Unit,
    onHeader: (bottom: Int) -> Unit,
    /** Algo tapa el libro: la búsqueda o una hoja. */
    onCovered: (Boolean) -> Unit,
    onChapter: (Link) -> Unit,
    onPosition: (BookPosition) -> Unit,
    onBookmark: () -> Unit,
    onPlace: (SavedPlace) -> Unit,
    onRemoveMark: () -> Unit,
    /** Lo que mide la barra de abajo o el cartel que la sustituye; 0 si no se ve ninguno. */
    onBar: (height: Int) -> Unit,
    onNewNote: () -> Unit,
    onOpenVoices: () -> Unit,
    onOpenFonts: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = settings.theme.palette
    val progress by state.progress.collectAsStateWithLifecycle()
    // Con el modo sin distracciones el libro se abre sin controles (RF-LECT-004); un toque central los muestra.
    var controlsVisible by rememberSaveable { mutableStateOf(!settings.distractionFree) }
    var panel by rememberSaveable { mutableStateOf<ReaderPanel?>(null) }
    // Sin voz no hay nada que pausar.
    LaunchedEffect(listen.state) { if (listen.state == ListenState.INACTIVE && panel == ReaderPanel.SLEEP) panel = null }
    val picking by state.picking.collectAsStateWithLifecycle()
    // Con la hoja de selección o la de un resaltado abierta, la barra podría tapar el texto (la hoja ya se aparta).
    val selecting by state.selecting.collectAsStateWithLifecycle()
    val tappedHighlight by state.tappedHighlight.collectAsStateWithLifecycle()

    LaunchedEffect(state.centerTaps) {
        state.centerTaps.collect {
            controlsVisible = !controlsVisible
            search.onFoundSeen()
        }
    }
    LaunchedEffect(state.settingsGestures) {
        state.settingsGestures.collect { panel = ReaderPanel.SETTINGS }
    }
    val covered = panel != null || search.open
    LaunchedEffect(covered) { onCovered(covered) }
    val currentHit = search.search?.current
    // Al abrir un resultado se ven los controles, aunque estuvieran ocultos.
    LaunchedEffect(currentHit) { if (currentHit != null) controlsVisible = true }
    BackHandler(enabled = search.open || currentHit != null) { if (search.open) search.onClose() else search.onEnd() }
    BackHandler(enabled = panel != null || picking != null) {
        panel = null
        listen.onPick(null)
    }
    // Al seleccionar, la pantalla se despeja: solo quedan el texto y la hoja de acciones (S-8).
    WindowBehavior(settings, systemBarsVisible = (!settings.distractionFree || controlsVisible || search.open) && !selecting)

    // El pie (página y progreso) siempre está a la vista salvo en modo sin distracciones, donde acompaña a los
    // controles. Solo cuando está fijo se le reserva espacio: si apareciera y desapareciera reservándolo, el área de
    // texto cambiaría de tamaño y el libro se repaginaría.
    val footerPinned = !settings.distractionFree
    val positions by state.positions.collectAsStateWithLifecycle()
    val pages = remember(state.toc, positions) {
        tocPages(state.toc.map { it.link.url().removeFragment() }, positions.map { it.locator.href.removeFragment() })
    }
    val currentEntry = currentTocEntry(pages, progress.bookPage)
    // Parte del libro en la que se está, como en la maqueta: el capítulo ya sale en el pie.
    val section = state.toc.take(currentEntry + 1).lastOrNull { it.depth == 0 }?.title
    Box(Modifier.fillMaxSize().background(Color(palette.background))) {
        // Márgenes en los cuatro lados (D-LEC-3, RF-LECT-007) sumados a las barras del sistema. Se usan los insets
        // "ignorando visibilidad" para que ocultar las barras no cambie el área de texto ni repagine el libro.
        val insets = fixedSystemBars().union(WindowInsets.displayCutout)
        val textHeight = Modifier
            .fillMaxSize()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Vertical))
            .padding(top = settings.marginTopDp.dp, bottom = settings.marginBottomDp.dp + if (footerPinned) footerHeight() else 0.dp)
        // Detrás del texto: solo le llegan los toques de los márgenes laterales.
        Box(textHeight.pointerInput(Unit) { detectTapGestures { onMarginTap(it.x) } })
        AndroidFragment<ReaderFragment>(
            textHeight
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal))
                .absolutePadding(left = settings.marginLeftDp.dp, right = settings.marginRightDp.dp),
        )
        var headerHeight by remember { mutableIntStateOf(0) }
        val underHeader = currentHit != null && search.foundArea != null && search.foundArea.top < headerHeight
        val headerVisible = controlsVisible && !selecting && !underHeader && !search.open
        LaunchedEffect(headerVisible, headerHeight) { onHeader(if (headerVisible) headerHeight else 0) }
        val pageBookmarks by state.pageBookmarks.collectAsStateWithLifecycle()
        val marked = pageBookmarks.isNotEmpty()
        // En continuo, cada marcador lleva la suya al lado de su renglón (LineRibbon).
        val ribbon = marked && !settings.scroll
        AnimatedVisibility(
            headerVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).onSizeChanged { if (it.height > 0) headerHeight = it.height },
        ) {
            ReaderTopBar(
                title = state.title,
                authors = state.authors,
                section = section,
                background = Color(palette.background),
                content = Color(palette.text),
                onBack = onBack,
                onSearch = search.onOpen.takeIf { currentHit == null },
                marked = ribbon,
            )
        }
        Ribbon(
            visible = ribbon && !selecting && !search.open,
            long = headerVisible,
            textTop = with(LocalDensity.current) { insets.getTop(this).toDp() } + settings.marginTopDp.dp,
            modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal)),
        )
        // Oculto al seleccionar, su espacio sigue reservado: el texto no se mueve.
        AnimatedVisibility(
            (footerPinned || controlsVisible) && !selecting && !search.open,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderFooter(
                progress,
                meter = listeningMeter ?: state.readingMeter,
                listening = listeningMeter != null,
                sleepLimit = listen.sleepLimit.takeIf { listeningMeter != null },
                sleepTimerEnded = listeningMeter != null && sleepTimerEnded,
                showChapter = !settings.scroll,
                background = Color(palette.background),
                content = Color(palette.text),
                positions = if (settings.progressScrubbing) positions else emptyList(),
                onPosition = onPosition,
            )
        }
        val bottomOverlay = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(fixedNavigationBars())
        val barVisible = controlsVisible && picking == null && panel == null && !selecting && tappedHighlight == null && currentHit == null && !search.open
        var barHeight by remember { mutableIntStateOf(0) }
        var hintHeight by remember { mutableIntStateOf(0) }
        // El cartel de elegir ocupa el sitio de la barra, y los avisos tampoco deben taparlo. Hasta medirlo, como ella.
        LaunchedEffect(barVisible, barHeight, picking, hintHeight) {
            onBar(if (picking != null) hintHeight.takeIf { it > 0 } ?: barHeight else if (barVisible) barHeight else 0)
        }
        AnimatedVisibility(
            barVisible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = bottomOverlay.padding(bottom = footerHeight() + BAR_MARGIN).onSizeChanged { if (it.height > 0) barHeight = it.height },
        ) {
            ReaderBottomBar(
                listen = listen,
                marked = marked,
                onToc = { panel = ReaderPanel.TOC },
                onNewNote = onNewNote,
                onBookmark = onBookmark,
                onSettings = { panel = ReaderPanel.SETTINGS },
                onSleepTimer = { panel = ReaderPanel.SLEEP },
                onMark = { panel = ReaderPanel.MARK },
            )
        }
        if (search.search != null && currentHit != null && !search.open) {
            SearchPillLayer(controlsVisible && panel == null && !selecting && tappedHighlight == null, search.foundArea, headerHeight) {
                SearchPill(search, search.search, currentHit, it)
            }
        }
        picking?.let {
            PickSentenceHint(
                it,
                onCancel = { listen.onPick(null) },
                bottomOverlay.padding(bottom = footerHeight() + BAR_MARGIN).onSizeChanged { size -> hintHeight = size.height },
            )
        }
        if (panel != null) {
            // Capa transparente: un toque fuera del panel lo cierra sin pasar página; el libro sigue visible.
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures { panel = null }
                },
            )
        }
        AnimatedVisibility(
            panel == ReaderPanel.TOC,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val places by state.places.collectAsStateWithLifecycle()
            TocPanel(
                entries = state.toc,
                pages = pages,
                current = currentEntry,
                places = places,
                onSelect = {
                    panel = null
                    onChapter(it)
                },
                onPlace = {
                    panel = null
                    onPlace(it)
                },
                onDismiss = { panel = null },
            )
        }
        AnimatedVisibility(
            panel == ReaderPanel.SLEEP,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { SleepPanel(listen, onDismiss = { panel = null }) }
        AnimatedVisibility(
            panel == ReaderPanel.MARK,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { MarkPanel(listen, onRemoveMark, onDismiss = { panel = null }) }
        // En horizontal, abajo apenas cabe: va a la derecha, con toda la altura (S-6).
        val window = LocalWindowInfo.current.containerSize
        val side = window.width > window.height
        AnimatedVisibility(
            panel == ReaderPanel.SETTINGS,
            enter = (if (side) slideInHorizontally { it } else slideInVertically { it }) + fadeIn(),
            exit = (if (side) slideOutHorizontally { it } else slideOutVertically { it }) + fadeOut(),
            modifier = Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter),
        ) {
            ReaderSettingsPanel(
                settings = settings,
                onChange = onSettingsChange,
                language = state.language,
                onOpenVoices = onOpenVoices,
                onOpenFonts = onOpenFonts,
                onDismiss = { panel = null },
                side = side,
            )
        }
        if (search.open) BookSearchScreen(search, state.toc, pages, positions.size)
    }
}

/**
 * Pone la barra de los resultados abajo o, si allí taparía el que se acaba de abrir ([area]), bajo la cabecera. No vuelve
 * abajo hasta que hace falta: al pasar varios seguidos, las flechas no se mueven de sitio más que lo justo.
 */
@Composable
private fun SearchPillLayer(visible: Boolean, area: RectF?, headerHeight: Int, pill: @Composable (Modifier) -> Unit) {
    var onTop by remember { mutableStateOf(false) }
    var height by remember { mutableIntStateOf(0) }
    var pillHeight by remember { mutableIntStateOf(0) }
    val below = with(LocalDensity.current) { (footerHeight() + PILL_MARGIN).toPx() } + fixedNavigationBars().getBottom(LocalDensity.current)
    LaunchedEffect(area, height, pillHeight) {
        if (area == null || pillHeight == 0) return@LaunchedEffect
        if (onTop && area.top < headerHeight + pillHeight) onTop = false
        if (!onTop && area.bottom > height - below - pillHeight) onTop = true
    }
    Box(Modifier.fillMaxSize().onSizeChanged { height = it.height }) {
        AnimatedVisibility(
            visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = if (onTop) {
                Modifier.align(Alignment.TopCenter).offset { IntOffset(0, headerHeight) }.padding(top = PILL_MARGIN)
            } else {
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(fixedNavigationBars()).padding(bottom = footerHeight() + PILL_MARGIN)
            },
        ) { pill(Modifier.onSizeChanged { pillHeight = it.height }) }
    }
}

private val PILL_MARGIN = 12.dp

/** Entre el pie y la barra de abajo. */
internal val BAR_MARGIN = 12.dp

/**
 * Pie del lector: "Pág. 18 de 714 · Capítulo 12/18", porcentaje y barra de progreso del libro. Con [positions], la barra
 * se puede mover manteniéndola pulsada; al soltarla se va a la página elegida.
 */
@Composable
private fun ReaderFooter(
    progress: ReadingProgress,
    meter: SessionMeter,
    listening: Boolean,
    sleepLimit: SleepLimit?,
    sleepTimerEnded: Boolean,
    showChapter: Boolean,
    background: Color,
    content: Color,
    positions: List<BookPosition>,
    onPosition: (BookPosition) -> Unit,
) {
    /** Punto elegido mientras se mueve la barra; null si no se está moviendo. */
    var scrub by remember { mutableStateOf<Float?>(null) }
    val currentProgress by rememberUpdatedState(progress.totalProgression.toFloat())
    val scrubbable = positions.isNotEmpty()
    val scrubbing = if (!scrubbable) {
        Modifier
    } else {
        Modifier
            // Si no, arrastrar desde un lado de la pantalla sería el gesto de volver.
            .systemGestureExclusion()
            .progressScrubbing(
                key = positions,
                inset = FOOTER_PADDING,
                start = { currentProgress },
                onMove = { scrub = it },
                onRelease = { onPosition(positions[positionIndex(it, positions.size)]) },
            )
            .semantics {
                setProgress { target ->
                    onPosition(positions[positionIndex(target, positions.size)])
                    true
                }
            }
            .padding(top = SCRUB_TOUCH_MARGIN)
    }
    val percent = (progress.totalProgression * 100).roundToInt().coerceIn(0, 100)
    val muted = content.copy(alpha = 0.65f)
    val style = MaterialTheme.typography.labelMedium
    val description = stringResource(R.string.reader_progress_description, percent)
    val bar = @Composable {
        LinearProgressIndicator(
            progress = { scrub ?: progress.totalProgression.toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(if (scrub == null) 2.dp else 8.dp).semantics { contentDescription = description },
            color = MaterialTheme.colorScheme.primary,
            trackColor = content.copy(alpha = 0.15f),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
    scrub?.let { fraction ->
        val index = positionIndex(fraction, positions.size)
        ScrubPreview(positions[index].chapter, page = index + 1, pages = positions.size, percent = (fraction * 100).roundToInt())
    }
    Column(
        Modifier
            .fillMaxWidth()
            .then(scrubbing)
            .background(background)
            .windowInsetsPadding(fixedNavigationBars())
            .height(footerHeight())
            .padding(horizontal = FOOTER_PADDING),
        verticalArrangement = Arrangement.Center,
    ) {
        // Android reserva la franja inferior para cambiar de app: para poder arrastrar la barra, va encima del texto.
        if (scrubbable) {
            bar()
            Spacer(Modifier.height(4.dp))
        }
        BoxWithConstraints {
            val shortPage = progress.bookPage?.let { stringResource(R.string.reader_book_page_unknown_total, it) }.orEmpty()
            val longPage = progress.bookPages?.let { stringResource(R.string.reader_book_page, progress.bookPage ?: 0, it) }?.takeIf { shortPage.isNotEmpty() } ?: shortPage
            val chapterPage = progress.chapterPage
            val chapterPages = progress.chapterPages
            val inChapter = if (showChapter && chapterPage != null && chapterPages != null) " " + stringResource(R.string.reader_chapter_pages, chapterPage, chapterPages) else ""
            val percentText = stringResource(R.string.reader_progress_percent, percent)
            // Si no cabe todo, se quita entero lo que menos importa, sin cortar palabras: las páginas de la sesión, las
            // del capítulo, el total del libro y «Pág.».
            val free = maxWidth - style.widthOf(listOf(percentText)) - 8.dp
            val room = free - CLOCK_EXTRAS - style.widthOf(listOf(LONGEST_TIME)) - if (sleepLimit == null) 0.dp else SLEEP_ROOM * textScale()
            val withChapter = style.widthOf(listOf(longPage + inChapter)) <= room
            val page = when {
                withChapter || style.widthOf(listOf(longPage)) <= room -> longPage
                style.widthOf(listOf(shortPage)) <= room -> shortPage
                else -> progress.bookPage?.toString().orEmpty()
            }
            val left = style.widthOf(listOf(if (withChapter) page + inChapter else page))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(page, Modifier.semantics { contentDescription = longPage }, color = muted, style = style, maxLines = 1)
                    // Solo el título se recorta si no cabe; las cifras se ven enteras.
                    if (withChapter && inChapter.isNotEmpty()) {
                        progress.chapterTitle?.let { title ->
                            Text(
                                " · $title",
                                color = muted,
                                style = style,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        Text(inChapter, color = muted, style = style, maxLines = 1)
                    }
                }
                ReadingClockButton(meter, listening, progress, muted, roomForPages = if (sleepLimit == null) free - left - CLOCK_EXTRAS else 0.dp, ended = sleepTimerEnded)
                sleepLimit?.let { SleepLimitLabel(it) }
                Text(percentText, color = muted, style = style, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (!scrubbable) {
            Spacer(Modifier.height(4.dp))
            bar()
        }
    }
}

/** Lo que queda del temporizador de la voz (docs/08, M-30). */
@Composable
private fun SleepLimitLabel(limit: SleepLimit) {
    val description = sleepStatus(limit)
    // Con la letra del sistema muy grande no cabe: el icono y la cifra.
    val large = textScale() > 1.5f
    val text = when (limit) {
        SleepLimit.EndOfChapter -> if (large) null else stringResource(R.string.reader_sleep_chapter)
        is SleepLimit.Minutes -> if (large) limit.left.toString() else stringResource(R.string.reader_sleep_minutes, limit.left)
    }
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(R.drawable.ic_timer), contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        text?.let { Text(it, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
    }
}

/**
 * Cronómetro de esta sesión, leída o escuchada (docs/08, M-19 a M-22). Un toque lo pausa y otro lo reanuda, salvo con
 * [ended]: el temporizador pausó la voz y solo se enseña lo escuchado.
 */
@Composable
private fun ReadingClockButton(
    meter: SessionMeter,
    listening: Boolean,
    progress: ReadingProgress,
    muted: Color,
    /** Lo que hay para el tiempo y las páginas de la sesión: si no caben, solo el tiempo. */
    roomForPages: Dp,
    ended: Boolean,
) {
    var measured by remember(meter) { mutableStateOf(meter.clock()) }
    val clock = if (ended) measured.copy(paused = true, waiting = false) else measured
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Con [progress] como clave se actualiza al pasar de página; entre páginas, cada segundo y solo a la vista.
    LaunchedEffect(meter, progress, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                measured = meter.clock()
                delay(1_000)
            }
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    val stopped = clock.paused || clock.waiting
    val color = if (stopped) accent else muted
    val label = stringResource(if (listening && meter.joint == null) R.string.reader_clock_listening else R.string.reader_clock)
    val status = stringResource(
        when {
            clock.waiting -> R.string.reader_clock_waiting
            clock.paused -> R.string.reader_clock_paused
            else -> R.string.reader_clock_running
        },
    )
    Row(
        Modifier
            .padding(start = 4.dp)
            .clip(CircleShape)
            .background(if (stopped) accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(
                enabled = !ended,
                onClickLabel = stringResource(
                    when {
                        clock.waiting -> R.string.reader_clock_start
                        clock.paused -> R.string.reader_clock_resume
                        else -> R.string.reader_clock_pause
                    },
                ),
                role = Role.Button,
            ) {
                meter.togglePause()
                measured = meter.clock()
            }
            .semantics { stateDescription = status }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painterResource(
                when {
                    clock.waiting -> R.drawable.ic_play
                    clock.paused -> R.drawable.ic_pause
                    listening -> R.drawable.ic_headphones
                    else -> R.drawable.ic_timer
                },
            ),
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(13.dp),
        )
        val style = MaterialTheme.typography.labelMedium
        val session = pluralStringResource(R.plurals.reader_clock_session, clock.pages, clock.time, clock.pages)
        val spoken = "${spokenTime(clock.minutes)}, ${pluralStringResource(R.plurals.reader_clock_pages, clock.pages, clock.pages)}"
        Text(
            when {
                clock.waiting -> stringResource(R.string.reader_clock_start)
                style.widthOf(listOf(session)) > roomForPages -> clock.time
                else -> session
            },
            if (clock.waiting) Modifier else Modifier.semantics { contentDescription = spoken },
            color = color,
            style = style,
            maxLines = 1,
        )
    }
}

/** Alto del pie. Crece con el tamaño de letra: si no, se cortaba el texto. */
@Composable
internal fun footerHeight(): Dp = with(LocalDensity.current) { maxOf(32.dp, MaterialTheme.typography.labelMedium.lineHeight.toDp() + 12.dp) }

private val FOOTER_PADDING = 16.dp

/** El icono y los márgenes del cronómetro. */
private val CLOCK_EXTRAS = 34.dp

/** Para reservarle sitio. */
private const val LONGEST_TIME = "10 h 59"

/** Lo que ocupa el temporizador de la voz con la letra normal. */
private val SLEEP_ROOM = 60.dp

/** Espacio sobre el pie que también responde al mover la barra, que es muy fina. */
private val SCRUB_TOUCH_MARGIN = 20.dp

/** A dónde se irá al soltar la barra. Va encima del pie porque el dedo lo tapa. */
@Composable
private fun ScrubPreview(chapter: String?, page: Int, pages: Int, percent: Int) {
    Popup(alignment = Alignment.BottomCenter, offset = with(LocalDensity.current) { IntOffset(0, -SCRUB_PREVIEW_OFFSET.roundToPx()) }) {
        FloatingCard(Modifier) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                chapter?.let { Text(it, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text(
                    stringResource(R.string.reader_book_page, page, pages) + " · " + stringResource(R.string.reader_progress_percent, percent),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private val SCRUB_PREVIEW_OFFSET = 72.dp

/** Orientación, pantalla encendida, barras del sistema y color de sus iconos mientras el lector está visible. */
@Composable
private fun WindowBehavior(settings: ReaderSettings, systemBarsVisible: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current

    DisposableEffect(settings.orientation) {
        activity.requestedOrientation = when (settings.orientation) {
            ReaderOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            ReaderOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    // RF-LECT-010: solo mientras se lee; la biblioteca no mantiene la pantalla encendida.
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    // El color de los iconos de las barras lo fija la app según el tema global (MainActivity).
    DisposableEffect(systemBarsVisible) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (systemBarsVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // Al cerrar una ventana que estaba encima (el diccionario, «Otra app»), Android 10 las deja a la vista.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) {
        if (focused && !systemBarsVisible) WindowCompat.getInsetsController(activity.window, view).hide(WindowInsetsCompat.Type.systemBars())
    }
}

/** Cabecera del lector: título y, debajo, autor y [section] en cursiva sobre un filete. */
@Composable
private fun ReaderTopBar(
    title: String,
    authors: String?,
    section: String?,
    background: Color,
    content: Color,
    onBack: () -> Unit,
    onSearch: (() -> Unit)?,
    marked: Boolean,
) {
    // También a los lados: en horizontal, la barra de los tres botones de Android tapaba el capítulo.
    val bars = fixedSystemBars().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    Column(Modifier.fillMaxWidth().background(background).windowInsetsPadding(bars)) {
        // Con la cinta puesta, la lupa se aparta.
        Row(Modifier.padding(start = 4.dp, end = if (marked) RIBBON_SPACE else 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back), tint = content)
            }
            Text(
                title,
                modifier = Modifier.weight(1f).padding(start = 8.dp, end = 12.dp),
                color = content,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            onSearch?.let {
                IconButton(onClick = it) {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.reader_search), tint = content)
                }
            }
        }
        val muted = content.copy(alpha = 0.65f)
        val style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MaterialTheme.typography.titleLarge.fontFamily, fontStyle = FontStyle.Italic)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(authors.orEmpty(), Modifier.weight(1f), color = muted, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            section?.let {
                Text(it, Modifier.weight(1f), color = muted, style = style, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp), color = content.copy(alpha = 0.2f))
    }
}

@Composable
private fun ReaderErrorMessage(reason: ReaderError, onBack: () -> Unit) {
    val (title, body) = when (reason) {
        ReaderError.BOOK_NOT_FOUND -> R.string.reader_error_not_found to null
        ReaderError.DAMAGED -> R.string.reader_error_damaged_title to R.string.reader_error_damaged
    }
    BirdMessage(R.drawable.ave_carpintero, 200.dp, stringResource(title), body?.let { stringResource(it) }) {
        Button(onClick = onBack) { Text(stringResource(R.string.action_back)) }
    }
}
