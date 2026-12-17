package io.github.guscoria.metanoiaatril.ui.reader

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

@Composable
fun ReaderScreen(viewModel: ReaderViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    when (val current = state) {
        ReaderUiState.Loading -> Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        // El fragmento solo se crea cuando la publicación ya está en ReaderSession.
        is ReaderUiState.Ready -> settings?.let { ReaderContent(current, it, viewModel::updateSettings, onBack) }
        is ReaderUiState.Error -> Surface(Modifier.fillMaxSize()) { ReaderErrorMessage(current.reason, onBack) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderContent(
    state: ReaderUiState.Ready,
    settings: ReaderSettings,
    onSettingsChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onBack: () -> Unit,
) {
    val palette = settings.theme.palette
    // Con el modo sin distracciones el libro se abre sin controles (RF-LECT-004); un toque central los muestra.
    var controlsVisible by rememberSaveable { mutableStateOf(!settings.distractionFree) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.centerTaps) { state.centerTaps.collect { controlsVisible = !controlsVisible } }
    WindowBehavior(settings, palette, systemBarsVisible = !settings.distractionFree || controlsVisible)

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
                    bottom = settings.marginBottomDp.dp,
                ),
        )
        AnimatedVisibility(controlsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            ReaderTopBar(
                title = state.title,
                background = Color(palette.background),
                content = Color(palette.text),
                onBack = onBack,
                onSettings = { showSettings = true },
            )
        }
    }
    if (showSettings) {
        ReaderSettingsSheet(settings, onSettingsChange, onDismiss = { showSettings = false })
    }
}

/** Orientación, pantalla encendida, barras del sistema y color de sus iconos mientras el lector está visible. */
@Composable
private fun WindowBehavior(settings: ReaderSettings, palette: ReaderPalette, systemBarsVisible: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    val appIsDark = isSystemInDarkTheme()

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
    DisposableEffect(systemBarsVisible, palette) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !palette.isDark
        controller.isAppearanceLightNavigationBars = !palette.isDark
        if (systemBarsVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = !appIsDark
            controller.isAppearanceLightNavigationBars = !appIsDark
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderTopBar(title: String, background: Color, content: Color, onBack: () -> Unit, onSettings: () -> Unit) {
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
