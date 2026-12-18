package io.github.guscoria.metanoiaatril.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.note.TRASH_DAYS
import io.github.guscoria.metanoiaatril.data.note.purgeAt

/** Papelera de notas (RF-NOT-019): de la eliminada más reciente a la más antigua, con la fecha de borrado definitivo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(viewModel: TrashViewModel, onBack: () -> Unit, onOpenNote: (String) -> Unit) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    BackHandler(enabled = selection.isNotEmpty(), onBack = viewModel::clearSelection)
    var confirmDeleteSelected by rememberSaveable { mutableStateOf(false) }
    if (confirmDeleteSelected) {
        ConfirmDialog(
            text = pluralStringResource(R.plurals.trash_empty_confirm, selection.size, selection.size),
            confirm = stringResource(R.string.trash_delete_forever),
            onConfirm = viewModel::deleteSelectedForever,
            onDismiss = { confirmDeleteSelected = false },
        )
    }
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }
    val count = cards?.size ?: 0
    if (confirmEmpty) {
        ConfirmDialog(
            text = pluralStringResource(R.plurals.trash_empty_confirm, count, count),
            confirm = stringResource(R.string.trash_empty),
            onConfirm = viewModel::emptyTrash,
            onDismiss = { confirmEmpty = false },
        )
    }
    Scaffold(
        topBar = {
            if (selection.isNotEmpty()) {
                SelectionBar(selection.size, onClose = viewModel::clearSelection) {
                    TextButton(onClick = viewModel::restoreSelected) { Text(stringResource(R.string.trash_restore)) }
                    TextButton(onClick = { confirmDeleteSelected = true }) { Text(stringResource(R.string.trash_delete_forever)) }
                }
            } else TopAppBar(
                title = { Text(stringResource(R.string.trash_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (count > 0) TextButton(onClick = { confirmEmpty = true }) { Text(stringResource(R.string.trash_empty)) }
                },
            )
        },
    ) { padding ->
        when (val current = cards) {
            null -> Unit
            emptyList<NoteCard>() -> Column(
                Modifier.fillMaxSize().padding(padding).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.trash_empty_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.trash_empty_body, TRASH_DAYS),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            else -> LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(minSize = 340.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(current, key = { it.note.id }) { card ->
                    NoteCardView(
                        card,
                        onClick = { if (selection.isEmpty()) onOpenNote(card.note.id) else viewModel.toggleSelection(card.note.id) },
                        selected = card.note.id in selection,
                        onLongClick = { viewModel.toggleSelection(card.note.id) },
                    ) {
                        card.note.purgeAt()?.let {
                            Text(
                                stringResource(R.string.trash_purge_on, noteDate(it)),
                                Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Confirmación de un borrado definitivo. */
@Composable
internal fun ConfirmDialog(text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
