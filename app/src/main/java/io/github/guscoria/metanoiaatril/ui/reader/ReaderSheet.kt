package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R

/**
 * Hoja del lector, pegada abajo y con asa (docs/diseno/atril-aves.html). No oscurece el libro. Con [side] es un panel
 * lateral de toda la altura, para horizontal (S-6).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderSheet(
    onDismiss: () -> Unit,
    maxHeightFraction: Float,
    side: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Altura de la ventana real (no de la pantalla): correcto también en ventana múltiple.
    val maxHeight = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * maxHeightFraction).toDp() }
    Surface(
        modifier = if (side) {
            Modifier
                .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                .padding(12.dp)
                .fillMaxHeight()
                .fillMaxWidth(SIDE_PANEL_WIDTH_FRACTION)
                .widthIn(max = 560.dp)
        } else {
            Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(max = maxHeight)
        },
        shape = if (side) RoundedCornerShape(28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 12.dp,
    ) {
        Column(if (side) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)) {
            DragHandle(onDismiss)
            content()
        }
    }
}

/** Se cierra deslizándola hacia abajo o tocándola, para no depender del gesto. */
@Composable
private fun DragHandle(onDismiss: () -> Unit) {
    val threshold = with(LocalDensity.current) { DISMISS_DRAG.toPx() }
    var dragged by remember { mutableFloatStateOf(0f) }
    val close = stringResource(R.string.action_close)
    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onVerticalDrag = { _, amount -> dragged += amount },
                    onDragEnd = { if (dragged > threshold) onDismiss() },
                )
            }
            .clickable(role = Role.Button, onClick = onDismiss)
            .semantics { contentDescription = close }
            .height(36.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.Center)
                .size(width = 48.dp, height = 5.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
        )
    }
}

private const val SIDE_PANEL_WIDTH_FRACTION = 0.5f
private val DISMISS_DRAG = 48.dp
