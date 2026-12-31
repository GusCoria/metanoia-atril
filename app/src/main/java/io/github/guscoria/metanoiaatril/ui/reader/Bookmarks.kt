package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.bookmark.BOOKMARK_DESCRIPTION_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.bookmark.BOOKMARK_TITLE_MAX_CHARS
import io.github.guscoria.metanoiaatril.data.db.BookmarkEntity
import io.github.guscoria.metanoiaatril.ui.notes.highlightBar

/**
 * La cinta roja de una página marcada, en paginado (docs/14, MA-7). Cuelga de la barra de estado o, si está oculta, del borde de la
 * pantalla. Sobre la cabecera sale entera ([long]); sin ella solo llega hasta [textTop], para no tapar el texto.
 */
@Composable
internal fun Ribbon(visible: Boolean, long: Boolean, textTop: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val length by animateDpAsState(if (long) RIBBON_LENGTH else (textTop - top).coerceIn(RIBBON_WIDTH, RIBBON_LENGTH))
    val description = stringResource(R.string.bookmark_on_page)
    AnimatedVisibility(visible, modifier.padding(top = top, end = 16.dp), enter = slideInVertically { -it }, exit = fadeOut()) {
        Canvas(Modifier.size(RIBBON_WIDTH, length).semantics { contentDescription = description }) {
            val ribbon = Path().apply {
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(size.width / 2, size.height - size.width / 2)
                lineTo(0f, size.height)
                close()
            }
            clipPath(ribbon) {
                drawRect(RIBBON_COLOR)
                drawRect(Color.Black.copy(alpha = 0.13f), size = Size(3.dp.toPx(), size.height))
            }
        }
    }
}

private val RIBBON_WIDTH = 16.dp
private val RIBBON_LENGTH = 44.dp

/** El mismo en todos los temas, como en la maqueta. */
internal val RIBBON_COLOR = Color(0xFFA8322A)

/** Lo que la cinta ocupa a la derecha de la cabecera. */
internal val RIBBON_SPACE = 38.dp

/** Marcadores y resaltados del libro abierto (docs/14, MA-9). */
@Composable
internal fun SavedPlaces(places: List<SavedPlace>, onSelect: (SavedPlace) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize()) {
        items(places, key = { it.id }) { place ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(place) }.padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.width(24.dp), contentAlignment = Alignment.TopCenter) {
                    if (place.color == null) {
                        Icon(painterResource(R.drawable.ic_bookmark), contentDescription = stringResource(R.string.bookmark), tint = colors.primary)
                    } else {
                        val description = stringResource(R.string.highlight_of, highlightColorName(place.color))
                        Box(Modifier.size(6.dp, 36.dp).background(Color(place.color), CircleShape).semantics { contentDescription = description })
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        place.title.ifEmpty { stringResource(R.string.bookmark_no_text) },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    place.chapter?.let {
                        Text(it, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                place.page?.let {
                    val description = stringResource(R.string.reader_search_page, it)
                    Text(it.toString(), Modifier.semantics { contentDescription = description }, color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = colors.outlineVariant)
        }
    }
}

/** Título y descripción de un marcador, los dos opcionales (RF-MAR-005; docs/14, MA-8). La página marcada no cambia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookmarkSheet(bookmark: BookmarkEntity, onSave: (title: String, description: String) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(bookmark.title) }
    var description by rememberSaveable { mutableStateOf(bookmark.description) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Los botones, fuera de lo que se desplaza: con el teclado abierto siguen a la vista.
        Column(Modifier.imePadding()) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.bookmark_edit_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                val place = listOfNotNull(bookmark.chapter, bookmark.page?.let { stringResource(R.string.reader_book_page_unknown_total, it) })
                Text(place.joinToString(" · "), color = muted, style = MaterialTheme.typography.bodyMedium)
                if (bookmark.pageText.isNotEmpty()) {
                    Text(
                        bookmark.pageText,
                        Modifier.highlightBar(MaterialTheme.colorScheme.outlineVariant.toArgb()),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.replace('\n', ' ').take(BOOKMARK_TITLE_MAX_CHARS) },
                    label = { Text(stringResource(R.string.bookmark_title)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(BOOKMARK_DESCRIPTION_MAX_CHARS) },
                    label = { Text(stringResource(R.string.bookmark_description)) },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                TextButton(onClick = { onSave(title, description) }) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}
