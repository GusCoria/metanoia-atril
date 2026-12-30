package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import io.github.guscoria.metanoiaatril.ui.theme.shrinkToFit
import org.readium.r2.shared.publication.Link

/** Hoja del índice: los capítulos y, en otra pestaña, los marcadores y resaltados del libro (docs/14, MA-9). */
@Composable
internal fun TocPanel(
    entries: List<TocEntry>,
    pages: List<Int?>,
    current: Int,
    places: List<SavedPlace>,
    onSelect: (Link) -> Unit,
    onPlace: (SavedPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    // Un libro sin índice solo tiene la otra. Como en los ajustes, se conserva al girar y se olvida al cerrar.
    var showPlaces by rememberSaveable { mutableStateOf(entries.isEmpty()) }
    val accent = MaterialTheme.colorScheme.primary
    ReaderSheet(stringResource(R.string.reader_toc), onDismiss, TOC_MAX_HEIGHT_FRACTION) {
        SecondaryTabRow(if (showPlaces) 1 else 0, containerColor = Color.Transparent, contentColor = accent) {
            listOf(R.string.toc_chapters, R.string.bookmarks_title).forEachIndexed { index, label ->
                Tab(
                    selected = showPlaces == (index == 1),
                    onClick = { showPlaces = index == 1 },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Con letra grande se encoge lo justo, en vez de cortarse.
                    text = { Text(stringResource(label), maxLines = 1, autoSize = LocalTextStyle.current.shrinkToFit()) },
                )
            }
        }
        // Las dos con toda la altura: si no, al cambiar de pestaña la hoja saltaría bajo el dedo.
        Box(Modifier.weight(1f)) {
            when {
                !showPlaces && entries.isNotEmpty() -> Chapters(entries, pages, current, onSelect)
                showPlaces && places.isNotEmpty() -> SavedPlaces(places, onPlace)
                else -> Text(
                    stringResource(if (showPlaces) R.string.bookmarks_none else R.string.toc_none),
                    Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Índice del libro (RF-LECT-002) como el de uno impreso: línea de puntos y página ([pages]), con sangría según el nivel
 * y el capítulo [current] marcado. Se abre por él.
 */
@Composable
private fun Chapters(entries: List<TocEntry>, pages: List<Int?>, current: Int, onSelect: (Link) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), state = rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))) {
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
