package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.CollectionWithBooks

/** Hoja que sale al mantener pulsada una colección, como la de un libro (docs/11, A-2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionOptionsSheet(
    collection: CollectionWithBooks,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                CollectionCover(collection, Modifier.size(width = 52.dp, height = 78.dp), large = false)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(collection.name, style = MaterialTheme.typography.titleLarge)
                    BookCount(collection)
                }
            }
            HorizontalDivider(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))
            fun then(action: () -> Unit) = {
                onDismiss()
                action()
            }
            if (collection.pinned) {
                Option(R.drawable.ic_pin, stringResource(R.string.collections_unpin), onClick = then(onTogglePin))
            } else {
                Option(R.drawable.ic_pin, stringResource(R.string.collections_pin), stringResource(R.string.collections_pin_detail), onClick = then(onTogglePin))
            }
            Option(R.drawable.ic_note, stringResource(R.string.collections_rename), onClick = then(onRename))
            Option(R.drawable.ic_image, stringResource(R.string.collections_cover_pick), onClick = then(onPickCover))
            // P-4: solo si tiene una imagen elegida.
            if (collection.coverPath != null) {
                Option(R.drawable.ic_book, stringResource(R.string.collections_cover_books), onClick = then(onClearCover))
            }
            Option(
                R.drawable.ic_delete,
                stringResource(R.string.collections_delete),
                stringResource(R.string.collections_delete_keeps_books),
                onClick = then(onDelete),
            )
        }
    }
}
