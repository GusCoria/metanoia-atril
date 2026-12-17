package io.github.guscoria.metanoiaatril.ui.reader

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.compose.AndroidFragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderOrientation
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(viewModel: ReaderViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    when (val current = state) {
        ReaderUiState.Loading -> Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        // El fragmento solo se crea cuando la publicación ya está en ReaderSession.
        is ReaderUiState.Ready -> settings?.let {
            val listenState by viewModel.listenState.collectAsStateWithLifecycle()
            ReaderContent(
                state = current,
                settings = it,
                onSettingsChange = viewModel::updateSettings,
                listen = ListenControls(listenState, viewModel::onListen, viewModel::stopListening),
                onBack = onBack,
            )
        }
        is ReaderUiState.Error -> Surface(Modifier.fillMaxSize()) { ReaderErrorMessage(current.reason, onBack) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderContent(
    state: ReaderUiState.Ready,
    settings: ReaderSettings,
    onSettingsChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    listen: ListenControls,
    onBack: () -> Unit,
) {
    val palette = settings.theme.palette
    val progress by state.progress.collectAsStateWithLifecycle()
    // Con el modo sin distracciones el libro se abre sin controles (RF-LECT-004); un toque central los muestra.
    var controlsVisible by rememberSaveable { mutableStateOf(!settings.distractionFree) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.centerTaps) { state.centerTaps.collect { controlsVisible = !controlsVisible } }
    LaunchedEffect(state.settingsGestures) { state.settingsGestures.collect { showSettings = true } }
    BackHandler(enabled = showSettings) { showSettings = false }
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
                listen = listen,
                onBack = onBack,
                onSettings = { showSettings = true },
            )
        }
        AnimatedVisibility(
            footerPinned || controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderFooter(progress, showChapter = !settings.scroll, background = Color(palette.background), content = Color(palette.text))
        }
        if (showSettings) {
            // Capa transparente: un toque fuera del panel lo cierra sin pasar página; el libro sigue visible.
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { showSettings = false } })
        }
        AnimatedVisibility(
            showSettings,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderSettingsPanel(
                settings = settings,
                onChange = onSettingsChange,
                onDismiss = { showSettings = false },
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility).padding(12.dp),
            )
        }
    }
}

/** Pie del lector: "Pág. 18 de 714 · Capítulo 12/18", porcentaje y barra de progreso del libro. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderFooter(progress: ReadingProgress, showChapter: Boolean, background: Color, content: Color) {
    val percent = (progress.totalProgression * 100).roundToInt().coerceIn(0, 100)
    val muted = content.copy(alpha = 0.65f)
    val style = MaterialTheme.typography.labelSmall
    val description = stringResource(R.string.reader_progress_description, percent)
    Column(
        Modifier
            .fillMaxWidth()
            .background(background)
            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .height(FOOTER_HEIGHT)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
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
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.totalProgression.toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(2.dp).semantics { contentDescription = description },
            color = content,
            trackColor = content.copy(alpha = 0.15f),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
}

private val FOOTER_HEIGHT = 32.dp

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
    listen: ListenControls,
    onBack: () -> Unit,
    onSettings: () -> Unit,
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
        ListenButtons(listen, content)
        // "Aa" es un icono tipográfico: el lector de pantalla anuncia su función, no las letras.
        val settingsLabel = stringResource(R.string.reader_settings)
        TextButton(onClick = onSettings, modifier = Modifier.semantics { contentDescription = settingsLabel }) {
            Text(
                stringResource(R.string.reader_settings_short),
                color = content,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

/** Controles de la lectura en voz alta que ve la pantalla. */
data class ListenControls(val state: ListenState, val onListen: () -> Unit, val onStop: () -> Unit)

/**
 * PROVISIONAL (prototipo de la Fase 2): botones de texto en la barra superior. La interfaz definitiva será la barra
 * inferior flotante con iconos (docs/08, "lector más inmersivo").
 */
@Composable
private fun ListenButtons(listen: ListenControls, content: Color) {
    // Android 13+: la notificación con controles necesita permiso. Si se niega, la voz funciona igual, sin notificación.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { listen.onListen() }
    val context = LocalContext.current
    val label = when (listen.state) {
        ListenState.INACTIVE -> R.string.tts_listen
        ListenState.PLAYING -> R.string.tts_pause
        ListenState.PAUSED -> R.string.tts_resume
    }
    TextButton(
        onClick = {
            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                listen.state == ListenState.INACTIVE &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else listen.onListen()
        },
    ) { Text(stringResource(label), color = content) }
    if (listen.state != ListenState.INACTIVE) {
        TextButton(onClick = listen.onStop) { Text(stringResource(R.string.tts_stop), color = content) }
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
