package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import io.github.guscoria.metanoiaatril.ui.theme.sheetEdge
import io.github.guscoria.metanoiaatril.ui.theme.tooSmallFor

/**
 * Hoja del lector, pegada abajo y con asa (docs/diseno/atril-aves.html). No oscurece el libro. Con [side] es un panel
 * lateral de toda la altura, para horizontal (S-6). Con [expandable], arrastrar el asa la sube hasta arriba. [content]
 * recibe si la hoja es más alta de lo que pide su contenido, por si algo debe quedar abajo. [title]: con lo que TalkBack
 * avisa de que ha salido; null si va en una ventana, que ya lo dice.
 */
@Composable
internal fun ReaderSheet(
    title: String?,
    onDismiss: () -> Unit,
    maxHeightFraction: Float,
    side: Boolean = false,
    expandable: Boolean = false,
    content: @Composable ColumnScope.(tall: Boolean) -> Unit,
) {
    // Altura de la ventana real (no de la pantalla): correcto también en ventana múltiple.
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val base = windowHeight * maxHeightFraction
    val full = if (expandable && !side) windowHeight - fixedStatusBars().getTop(density).toFloat() else base
    val threshold = with(density) { DRAG_THRESHOLD.toPx() }
    var expanded by remember { mutableStateOf(false) }
    var dragged by remember { mutableFloatStateOf(0f) }
    // Sigue al dedo y, al soltarla, va hasta arriba o vuelve a su altura.
    val height by animateFloatAsState(
        ((if (expanded) full else base) - dragged).coerceIn(base, full),
        if (dragged == 0f) spring() else snap(),
    )
    val heightDp = with(density) { height.toDp() }
    val pane = if (title == null) {
        Modifier
    } else {
        Modifier.semantics {
            paneTitle = title
            // TalkBack entra en ella, y no en la cabecera del libro.
            isTraversalGroup = true
            traversalIndex = -1f
        }
    }
    Surface(
        modifier = if (side) {
            pane
                .windowInsetsPadding(fixedSystemBars())
                .padding(12.dp)
                .fillMaxHeight()
                .fillMaxWidth(SIDE_PANEL_WIDTH_FRACTION)
                .widthIn(max = 560.dp)
        } else {
            pane.widthIn(max = 640.dp).fillMaxWidth().heightIn(min = if (height > base) heightDp else 0.dp, max = heightDp)
        },
        shape = if (side) RoundedCornerShape(28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 12.dp,
        border = sheetEdge(),
    ) {
        Column(if (side) Modifier else Modifier.windowInsetsPadding(fixedNavigationBars())) {
            // Para TalkBack, el contenido antes que el asa, que dice «Cerrar».
            val last = if (title == null) Modifier else Modifier.semantics { traversalIndex = 1f }
            DragHandle(
                onDismiss = onDismiss,
                onDrag = { dragged += it },
                onDragEnd = {
                    when {
                        dragged < -threshold -> expanded = full > base
                        expanded && dragged in threshold..(full - base + threshold) -> expanded = false
                        dragged > threshold -> onDismiss()
                    }
                    dragged = 0f
                },
                // Para TalkBack, que no puede arrastrar.
                modifier = if (full == base) {
                    last
                } else {
                    last.semantics {
                        if (expanded) collapse { expanded = false; true } else expand { expanded = true; true }
                    }
                },
            )
            content(side || height > base)
        }
    }
}

/** Se cierra deslizándola hacia abajo o tocándola, para no depender del gesto. */
@Composable
private fun DragHandle(onDismiss: () -> Unit, onDrag: (Float) -> Unit, onDragEnd: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val close = stringResource(R.string.action_close)
    Box(
        modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, amount -> onDrag(amount) },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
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
private val DRAG_THRESHOLD = 48.dp

/** Pestañas de una hoja, todas del mismo tamaño. Si para caber quedaran más pequeñas que la letra normal, se deslizan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetTabs(names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val asked = MaterialTheme.typography.titleSmall
    BoxWithConstraints {
        val fitted = asked.fitting(names, maxWidth / names.size - TAB_PADDING * 2)
        val sliding = fitted.tooSmallFor(asked)
        val tabs = @Composable {
            names.forEachIndexed { index, name ->
                Tab(index == selected, { onSelect(index) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
                    Text(
                        name,
                        Modifier.padding(horizontal = if (sliding) 16.dp else TAB_PADDING, vertical = 14.dp),
                        style = if (sliding) asked else fitted,
                        maxLines = 1,
                    )
                }
            }
        }
        val accent = MaterialTheme.colorScheme.primary
        if (sliding) {
            SecondaryScrollableTabRow(selected, containerColor = Color.Transparent, contentColor = accent, edgePadding = 0.dp, tabs = tabs)
        } else {
            SecondaryTabRow(selected, containerColor = Color.Transparent, contentColor = accent, tabs = tabs)
        }
    }
}

private val TAB_PADDING = 6.dp
