package io.github.guscoria.metanoiaatril.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.theme.birdTint
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import io.github.guscoria.metanoiaatril.ui.theme.shrinkToFit

/**
 * Cabecera de las pestañas: título grande con un filete doble debajo (docs/diseno/atril-aves.html). Con [onBack], la
 * flecha para volver, en las pantallas que se abren desde una pestaña.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SectionTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) = BoxWithConstraints {
    val style = if (onBack == null) sectionTitleStyle(maxWidth) else MaterialTheme.typography.headlineMedium
    Column {
        TopAppBar(
            title = { BarTitle(title, style) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                }
            },
            actions = actions,
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp))
        Spacer(Modifier.height(8.dp))
    }
}

/** Cuántos iconos lleva la cabecera de cada sección: al añadir o quitar uno, cambiarlo también aquí. */
private val SECTION_ICONS = listOf(
    R.string.library_title to 4,
    R.string.collections_title to 1,
    R.string.notes_title to 3,
    R.string.saved_title to 2,
    R.string.settings_title to 0,
)

/** El mayor tamaño con el que caben los cinco títulos, cada uno con sus iconos: todos van iguales (docs/08, M-44). */
@Composable
private fun sectionTitleStyle(barWidth: Dp): TextStyle {
    val asked = MaterialTheme.typography.headlineMedium
    // 48 dp por icono y 24 de los márgenes de la barra.
    return SECTION_ICONS.map { (title, icons) -> asked.fitting(listOf(stringResource(title)), barWidth - 48.dp * icons - 24.dp) }
        .minBy { it.fontSize.value }
}

/** En una línea: la barra no crece, y con letra grande la segunda se montaba sobre la hora del teléfono. */
@Composable
internal fun BarTitle(title: String, style: TextStyle = LocalTextStyle.current) =
    Text(title, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = style.shrinkToFit(min = 14.sp))

/** Para que el texto de un TextButton quede al ras del margen: Material le deja 12 dp a cada lado. */
internal fun Modifier.textFlush(end: Boolean = false) = offset(x = if (end) 12.dp else (-12).dp)

/** Pantalla sin contenido: un ave, qué pasa y, si hace falta, qué hacer. */
@Composable
internal fun BirdMessage(
    @DrawableRes bird: Int,
    birdWidth: Dp,
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        // Con desplazamiento: en horizontal o con letra grande no cabe entero.
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Bird(bird, birdWidth)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        action()
    }
}

/** Un ave con los colores del tema. Es un adorno: los lectores de pantalla no la anuncian. */
@Composable
internal fun Bird(@DrawableRes bird: Int, width: Dp) {
    Image(
        painterResource(bird),
        contentDescription = null,
        modifier = Modifier.width(width),
        colorFilter = ColorFilter.colorMatrix(MaterialTheme.colorScheme.birdTint()),
    )
}

/**
 * En un diálogo a pantalla completa: la ventana del diálogo no hereda los iconos de las barras del sistema. Se ponen
 * acordes con el tema, como en MainActivity. Va dentro del contenido del diálogo.
 */
@Composable
internal fun DialogSystemBars() {
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    LaunchedEffect(light) {
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
}
