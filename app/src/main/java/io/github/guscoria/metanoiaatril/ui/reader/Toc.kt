package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import org.readium.r2.shared.publication.Link

/**
 * Índice del libro (RF-LECT-002) como el de uno impreso: línea de puntos y página ([pages]), con sangría según el nivel
 * y el capítulo [current] marcado. Se abre por él.
 */
@Composable
internal fun TocPanel(entries: List<TocEntry>, pages: List<Int?>, current: Int, onSelect: (Link) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ReaderSheet(onDismiss, TOC_MAX_HEIGHT_FRACTION) {
        Text(
            stringResource(R.string.reader_toc),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
        )
        LazyColumn(state = rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))) {
            itemsIndexed(entries) { index, entry ->
                val isCurrent = index == current
                val color = if (isCurrent) colors.primary else colors.onSurface
                val style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(entry.link) }
                        .semantics { selected = isCurrent }
                        .padding(start = 32.dp + 16.dp * entry.depth, end = 32.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    // Los puntos salen del final del último renglón del título, que puede ocupar varios.
                    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                    val page = pages.getOrNull(index)
                    Text(
                        entry.title,
                        Modifier.weight(1f).alignBy(LastBaseline).drawBehind {
                            val text = layout ?: return@drawBehind
                            val last = text.lineCount - 1
                            val start = text.getLineRight(last) + 8.dp.toPx()
                            if (page == null || start >= size.width) return@drawBehind
                            val y = text.getLineBaseline(last)
                            drawLine(
                                colors.outlineVariant,
                                Offset(start, y),
                                Offset(size.width, y),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 5.dp.toPx())),
                            )
                        },
                        color = color,
                        style = style,
                        onTextLayout = { layout = it },
                    )
                    page?.let { Text(it.toString(), Modifier.padding(start = 8.dp).alignBy(LastBaseline), color = color, style = style) }
                }
            }
        }
    }
}

/**
 * Página (desde 1) en que empieza el archivo de cada entrada del índice. Si varias comparten archivo, solo la primera
 * lleva página: dónde empiezan las demás no se sabe.
 * shortcut: supone que la primera entrada empieza con su archivo, lo habitual; si no, la página puede ser algo anterior.
 */
internal fun <T> tocPages(entryFiles: List<T>, positionFiles: List<T>): List<Int?> {
    val starts = positionFiles.withIndex().groupBy({ it.value }, { it.index + 1 })
    val seen = mutableSetOf<T>()
    return entryFiles.map { file -> if (seen.add(file)) starts[file]?.first() else null }
}

/** Entrada del índice en la que está [page]; -1 si aún no se sabe o está antes de la primera. */
internal fun currentTocEntry(pages: List<Int?>, page: Int?): Int = if (page == null) -1 else pages.indexOfLast { it != null && it <= page }

private const val TOC_MAX_HEIGHT_FRACTION = 0.75f
