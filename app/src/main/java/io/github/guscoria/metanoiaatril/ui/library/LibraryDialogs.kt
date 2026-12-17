package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.ImportFailure
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.db.BookEntity

/** Resultado de cada archivo importado (RF-IMP-001). */
@Composable
fun ImportResultsDialog(results: List<ImportResult>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_results_title)) },
        text = {
            LazyColumn {
                items(results) { result ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(result.fileName, style = MaterialTheme.typography.labelLarge)
                        Text(
                            resultMessage(result),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (result is ImportResult.Failed) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

@Composable
private fun resultMessage(result: ImportResult): String = when (result) {
    is ImportResult.Imported -> stringResource(R.string.import_result_imported, result.title)
    is ImportResult.Duplicate -> stringResource(R.string.import_result_duplicate, result.existingTitle)
    is ImportResult.Failed -> stringResource(
        when (result.reason) {
            ImportFailure.UNREADABLE -> R.string.import_failure_unreadable
            ImportFailure.NOT_EPUB -> R.string.import_failure_not_epub
            ImportFailure.DAMAGED -> R.string.import_failure_damaged
            ImportFailure.DESTINATION_UNAVAILABLE -> R.string.import_failure_destination
            ImportFailure.UNEXPECTED -> R.string.import_failure_unexpected
        },
    )
}

/** Confirma marcar el libro como terminado o, si ya lo está, empezar a leerlo de nuevo (docs/03, §1.1). */
@Composable
fun ReadingStateDialog(book: BookEntity, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val finished = book.finishedAt != null
    val action = stringResource(if (finished) R.string.library_restart else R.string.library_mark_finished)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(action) },
        text = {
            Text(stringResource(if (finished) R.string.library_restart_detail else R.string.library_mark_finished_detail, book.title))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(if (finished) R.string.library_restart_confirm else R.string.library_mark_finished_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
