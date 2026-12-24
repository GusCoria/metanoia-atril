package io.github.guscoria.metanoiaatril.ui.reader

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.AtrilFolder
import io.github.guscoria.metanoiaatril.data.book.BookFiles
import io.github.guscoria.metanoiaatril.data.book.ImportFailure
import io.github.guscoria.metanoiaatril.data.book.ImportResult
import io.github.guscoria.metanoiaatril.data.book.StorageLocation
import io.github.guscoria.metanoiaatril.data.book.isStarted
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SectionTopBar
import io.github.guscoria.metanoiaatril.ui.folder.folderLabel
import io.github.guscoria.metanoiaatril.ui.folder.rememberWithFolder
import io.github.guscoria.metanoiaatril.ui.library.percent
import io.github.guscoria.metanoiaatril.ui.library.resultMessage

/** El libro no tiene su archivo: qué pasó y «Buscar el archivo» (docs/11, etapa 2 de la carpeta). */
@Composable
internal fun MissingFileScreen(state: ReaderUiState.NoFile, onFile: (Uri) -> Unit, onFailureClosed: () -> Unit, onBack: () -> Unit) {
    val book = state.book
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onFile) }
    // Se guardará en `libros`: sin la carpeta de Atril, antes la pide.
    val find = rememberWithFolder { pickFile.launch(arrayOf(BookFiles.EPUB_MIME, "application/octet-stream")) }
    Scaffold(topBar = { SectionTopBar(book.title, onBack) }) { padding ->
        BirdMessage(
            R.drawable.ave_carpintero,
            200.dp,
            stringResource(if (book.hasFile) R.string.reader_error_unavailable_title else R.string.find_from_backup_title),
            explanation(book, state.inAtrilFolder),
            Modifier.padding(padding),
        ) {
            Button(onClick = find) { Text(stringResource(R.string.find_file)) }
        }
    }
    state.failed?.let { failed ->
        FailureDialog(book, failed, onClose = onFailureClosed) {
            onFailureClosed()
            find()
        }
    }
}

@Composable
private fun explanation(book: BookEntity, inAtrilFolder: Boolean): String {
    if (!book.hasFile) {
        val next = if (book.isStarted) stringResource(R.string.find_from_backup_progress, book.percent) else stringResource(R.string.find_from_backup_new)
        return stringResource(R.string.find_from_backup) + "\n\n" + next
    }
    val what = when {
        inAtrilFolder -> stringResource(R.string.find_gone, stringResource(R.string.move_from_folder, "«${AtrilFolder.BOOKS}»"))
        book.storageLocation == StorageLocation.EXTERNAL ->
            stringResource(R.string.find_gone_elsewhere, stringResource(R.string.move_from_folder, folderLabel(book.fileUri.toUri())))
        else -> stringResource(R.string.find_gone, stringResource(R.string.move_from_app))
    }
    return what + "\n\n" + stringResource(R.string.find_kept)
}

@Composable
private fun FailureDialog(book: BookEntity, failed: ImportResult.Failed, onClose: () -> Unit, onPickAnother: () -> Unit) {
    val otherBook = failed.reason == ImportFailure.NOT_THIS_BOOK
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (otherBook) R.string.find_not_same_title else R.string.import_failed_title)) },
        text = { Text(if (otherBook) stringResource(R.string.find_not_same, failed.fileName, book.title) else resultMessage(failed)) },
        confirmButton = { TextButton(onClick = onPickAnother) { Text(stringResource(R.string.find_pick_another)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) } },
    )
}
