package io.github.guscoria.metanoiaatril.ui.library

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.isStarted
import io.github.guscoria.metanoiaatril.data.book.languageKey
import io.github.guscoria.metanoiaatril.data.db.BookEntity

/**
 * Hoja que sale al mantener pulsado un libro (docs/diseno/atril-aves.html, «Opciones del libro»). Sin [onSelect] no
 * ofrece «Seleccionar varios»; con [onRemoveFromCollection], «Quitar de esta colección» (dentro de una colección).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookOptionsSheet(
    book: BookEntity,
    hasFile: Boolean,
    collectionNames: List<String>,
    suspendedCount: Int,
    onSelect: (() -> Unit)?,
    onRemoveFromCollection: (() -> Unit)?,
    onToggleFavorite: () -> Unit,
    onChooseCollections: () -> Unit,
    onChangeState: () -> Unit,
    onRecoverNotes: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(book, Modifier.size(width = 52.dp, height = 78.dp))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(book.title, style = MaterialTheme.typography.titleLarge)
                    val progress = when {
                        book.finishedAt != null -> stringResource(R.string.library_finished)
                        book.isStarted -> stringResource(R.string.library_progress, book.percent)
                        else -> null
                    }
                    Text(
                        listOfNotNull(
                            book.authors ?: stringResource(R.string.library_no_author),
                            book.languageKey?.let(::languageName),
                            progress,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))
            fun then(action: () -> Unit) = {
                onDismiss()
                action()
            }
            val finished = book.finishedAt != null
            // Empieza la selección con este libro ya elegido (docs/11, V-1).
            onSelect?.let { Option(R.drawable.ic_select, stringResource(R.string.library_select_several), onClick = then(it)) }
            Option(
                R.drawable.ic_favorite,
                stringResource(if (book.favorite) R.string.library_favorite_remove else R.string.library_favorite_add),
                onClick = then(onToggleFavorite),
            )
            Option(
                R.drawable.ic_collections,
                stringResource(R.string.collections_title),
                collectionNames.joinToString(", ").ifEmpty { null },
                onClick = then(onChooseCollections),
            )
            onRemoveFromCollection?.let { Option(R.drawable.ic_close, stringResource(R.string.collections_remove_book), onClick = then(it)) }
            Option(
                if (finished) R.drawable.ic_undo else R.drawable.ic_check,
                stringResource(if (finished) R.string.library_restart else R.string.library_mark_finished),
                onClick = then(onChangeState),
            )
            if (suspendedCount > 0) {
                Option(R.drawable.ic_note, stringResource(R.string.recover_menu, suspendedCount), onClick = then(onRecoverNotes))
            }
            if (hasFile) Option(R.drawable.ic_move, stringResource(R.string.move_title), onClick = then(onMove))
            Option(R.drawable.ic_delete, stringResource(R.string.library_delete), stringResource(R.string.library_delete_keeps_notes), onClick = then(onDelete))
        }
    }
}

/** Hoja inferior con un título y sus [Option], en lugar de un menú desplegable (docs/11, etapa 2 de la carpeta). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionsSheet(title: String, onDismiss: () -> Unit, options: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(title, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            OptionsDivider()
            options()
        }
    }
}

@Composable
internal fun OptionsDivider() = HorizontalDivider(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))

/** [selected]: es una de varias opciones excluyentes, y la elegida lleva una ✓. */
@Composable
internal fun Option(
    @DrawableRes icon: Int,
    label: String,
    detail: String? = null,
    enabled: Boolean = true,
    selected: Boolean? = null,
    onClick: () -> Unit,
) {
    val click = if (selected == null) {
        Modifier.clickable(enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected, enabled, Role.RadioButton, onClick = onClick)
    }
    Row(
        Modifier.fillMaxWidth().then(click).alpha(if (enabled) 1f else 0.38f).heightIn(min = 56.dp).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null)
        Column(Modifier.weight(1f).padding(start = 20.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected == true) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
