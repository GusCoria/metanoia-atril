package io.github.guscoria.metanoiaatril.ui.reader

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.compose.AndroidFragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderOrientation
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import kotlin.math.roundToInt
import org.readium.r2.shared.publication.Link

@Composable
fun ReaderScreen(viewModel: ReaderViewModel, onBack: () -> Unit, onOpenNote: (String) -> Unit, onNewNote: (String) -> Unit) {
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
            val hasMark by viewModel.hasMark.collectAsStateWithLifecycle()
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
                    onPick = viewModel::pickSentence,
                    onGoToMark = viewModel::goToMark.takeIf { hasMark },
                ),
                onChapter = viewModel::goToChapter,
                onPosition = viewModel::goToPosition,
                onNewNote = { viewModel.createChapterNote(onNewNote) },
                onBack = onBack,
            )
            val selecting by current.selecting.collectAsStateWithLifecycle()
            SelectionLayer(viewModel, current, selecting, onOpenNote)
            val justFinished by viewModel.justFinished.collectAsStateWithLifecycle()
            if (justFinished) FinishedNotice(viewModel::onFinishedNoticeClosed)
            val problem by viewModel.ttsProblem.collectAsStateWithLifecycle()
            problem?.let { TtsProblemDialog(it, current.voice.language, viewModel::dismissTtsProblem) }
        }
        is ReaderUiState.Error -> Surface(Modifier.fillMaxSize()) { ReaderErrorMessage(current.reason, onBack) }
    }
}

/** Aviso con Deshacer tras marcar el libro como terminado (docs/03, §1.1). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinishedNotice(onClosed: (undo: Boolean) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val message = stringResource(R.string.reader_finished)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(Unit) {
        onClosed(snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed)
    }
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(bottom = FOOTER_HEIGHT)) {
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderContent(
    state: ReaderUiState.Ready,
    settings: ReaderSettings,
    onSettingsChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    listen: ListenControls,
    onChapter: (Link) -> Unit,
    onPosition: (BookPosition) -> Unit,
    onNewNote: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = settings.theme.palette
    val progress by state.progress.collectAsStateWithLifecycle()
    // Con el modo sin distracciones el libro se abre sin controles (RF-LECT-004); un toque central los muestra.
    var controlsVisible by rememberSaveable { mutableStateOf(!settings.distractionFree) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showToc by rememberSaveable { mutableStateOf(false) }
    val picking by state.picking.collectAsStateWithLifecycle()
    // Con la hoja de selección o la de un resaltado abierta, la barra podría tapar el texto (la hoja ya se aparta).
    val selecting by state.selecting.collectAsStateWithLifecycle()
    val tappedHighlight by state.tappedHighlight.collectAsStateWithLifecycle()

    LaunchedEffect(state.centerTaps) { state.centerTaps.collect { controlsVisible = !controlsVisible } }
    LaunchedEffect(state.settingsGestures) {
        state.settingsGestures.collect {
            showToc = false
            showSettings = true
        }
    }
    BackHandler(enabled = showSettings || showToc || picking != null) {
        showSettings = false
        showToc = false
        listen.onPick(null)
    }
    WindowBehavior(settings, systemBarsVisible = !settings.distractionFree || controlsVisible)

    // El pie (página y progreso) siempre está a la vista salvo en modo sin distracciones, donde acompaña a los
    // controles. Solo cuando está fijo se le reserva espacio: si apareciera y desapareciera reservándolo, el área de
    // texto cambiaría de tamaño y el libro se repaginaría.
    val footerPinned = !settings.distractionFree
    Box(Modifier.fillMaxSize().background(Color(palette.background))) {
        // Márgenes en los cuatro lados (D-LEC-3, RF-LECT-007) sumados a las barras del sistema. Se usan los insets
        // "ignorando visibilidad" para que ocultar las barras no cambie el área de texto ni repagine el libro.
        AndroidFragment<ReaderFragment>(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                .padding(
                    start = settings.marginLeftDp.dp,
                    top = settings.marginTopDp.dp,
                    end = settings.marginRightDp.dp,
                    bottom = settings.marginBottomDp.dp + if (footerPinned) FOOTER_HEIGHT else 0.dp,
                ),
        )
        AnimatedVisibility(controlsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            ReaderTopBar(
                title = state.title,
                background = Color(palette.background),
                content = Color(palette.text),
                onBack = onBack,
            )
        }
        AnimatedVisibility(
            footerPinned || controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val positions by state.positions.collectAsStateWithLifecycle()
            ReaderFooter(
                progress,
                showChapter = !settings.scroll,
                background = Color(palette.background),
                content = Color(palette.text),
                positions = if (settings.progressScrubbing) positions else emptyList(),
                onPosition = onPosition,
            )
        }
        val bottomOverlay = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
        AnimatedVisibility(
            controlsVisible && picking == null && !showSettings && !showToc && !selecting && tappedHighlight == null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = bottomOverlay.padding(bottom = FOOTER_HEIGHT + 12.dp),
        ) {
            ReaderBottomBar(
                listen = listen,
                onToc = { showToc = true }.takeIf { state.toc.isNotEmpty() },
                onNewNote = onNewNote,
                onSettings = { showSettings = true },
            )
        }
        picking?.let { PickSentenceHint(it, onCancel = { listen.onPick(null) }, bottomOverlay.padding(bottom = FOOTER_HEIGHT + 12.dp)) }
        if (showSettings || showToc) {
            // Capa transparente: un toque fuera del panel lo cierra sin pasar página; el libro sigue visible.
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures {
                        showSettings = false
                        showToc = false
                    }
                },
            )
        }
        AnimatedVisibility(
            showToc,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = bottomOverlay,
        ) {
            TocPanel(
                entries = state.toc,
                onSelect = {
                    showToc = false
                    onChapter(it)
                },
                modifier = Modifier.padding(12.dp),
            )
        }
        // En horizontal, abajo apenas cabe: va a la derecha, con toda la altura (S-6).
        val window = LocalWindowInfo.current.containerSize
        val side = window.width > window.height
        AnimatedVisibility(
            showSettings,
            enter = (if (side) slideInHorizontally { it } else slideInVertically { it }) + fadeIn(),
            exit = (if (side) slideOutHorizontally { it } else slideOutVertically { it }) + fadeOut(),
            modifier = Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter),
        ) {
            ReaderSettingsPanel(
                settings = settings,
                onChange = onSettingsChange,
                voice = state.voice,
                onDismiss = { showSettings = false },
                side = side,
                modifier = Modifier
                    .windowInsetsPadding(if (side) WindowInsets.systemBarsIgnoringVisibility else WindowInsets.navigationBarsIgnoringVisibility)
                    .padding(12.dp),
            )
        }
    }
}

/**
 * Pie del lector: "Pág. 18 de 714 · Capítulo 12/18", porcentaje y barra de progreso del libro. Con [positions], la barra
 * se puede mover manteniéndola pulsada; al soltarla se va a la página elegida.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderFooter(
    progress: ReadingProgress,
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
    val style = MaterialTheme.typography.labelSmall
    val description = stringResource(R.string.reader_progress_description, percent)
    val bar = @Composable {
        LinearProgressIndicator(
            progress = { scrub ?: progress.totalProgression.toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(if (scrub == null) 2.dp else 8.dp).semantics { contentDescription = description },
            color = content,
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
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .height(FOOTER_HEIGHT)
            .padding(horizontal = FOOTER_PADDING),
        verticalArrangement = Arrangement.Center,
    ) {
        // Android reserva la franja inferior para cambiar de app: para poder arrastrar la barra, va encima del texto.
        if (scrubbable) {
            bar()
            Spacer(Modifier.height(4.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                progress.bookPage?.let { page ->
                    val book = progress.bookPages
                        ?.let { stringResource(R.string.reader_book_page, page, it) }
                        ?: stringResource(R.string.reader_book_page_unknown_total, page)
                    Text(book, color = muted, style = style, maxLines = 1)
                }
                // Solo el título se recorta si no cabe; las cifras siempre se ven.
                val chapterPage = progress.chapterPage
                val chapterPages = progress.chapterPages
                if (showChapter && chapterPage != null && chapterPages != null) {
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
                    Text(" " + stringResource(R.string.reader_chapter_pages, chapterPage, chapterPages), color = muted, style = style, maxLines = 1)
                }
            }
            Text(
                stringResource(R.string.reader_progress_percent, percent),
                color = muted,
                style = style,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (!scrubbable) {
            Spacer(Modifier.height(4.dp))
            bar()
        }
    }
}

internal val FOOTER_HEIGHT = 32.dp
private val FOOTER_PADDING = 16.dp

/** Espacio sobre el pie que también responde al mover la barra, que es muy fina. */
private val SCRUB_TOUCH_MARGIN = 20.dp

/** A dónde se irá al soltar la barra. Va encima del pie porque el dedo lo tapa. */
@Composable
private fun ScrubPreview(chapter: String?, page: Int, pages: Int, percent: Int) {
    Popup(alignment = Alignment.BottomCenter, offset = with(LocalDensity.current) { IntOffset(0, -SCRUB_PREVIEW_OFFSET.roundToPx()) }) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 3.dp, shadowElevation = 12.dp) {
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderTopBar(
    title: String,
    background: Color,
    content: Color,
    onBack: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(background)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back), tint = content)
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = content,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReaderErrorMessage(reason: ReaderError, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(
                when (reason) {
                    ReaderError.BOOK_NOT_FOUND -> R.string.reader_error_not_found
                    ReaderError.FILE_UNAVAILABLE -> R.string.reader_error_unavailable
                    ReaderError.DAMAGED -> R.string.reader_error_damaged
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBack) { Text(stringResource(R.string.action_back)) }
    }
}
