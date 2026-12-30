package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.ui.folder.rememberWithFolder

/**
 * La hoja de opciones del libro [optionsId] y lo que se abre desde ella. La usan la biblioteca y la pantalla de una
 * colección; con [collectionId], la hoja ofrece «Quitar de esta colección» en lugar de «Seleccionar varios».
 */
@Composable
internal fun BookActions(
    viewModel: LibraryViewModel,
    optionsId: Long?,
    onDismissOptions: () -> Unit,
    onOpenBook: (Long) -> Unit,
    collectionId: String? = null,
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val suspendedNotes by viewModel.suspendedNotes.collectAsStateWithLifecycle()
    val recovering by viewModel.recovering.collectAsStateWithLifecycle()
    val moving by viewModel.moving.collectAsStateWithLifecycle()
    val moveReport by viewModel.moveReport.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    val timesFinished by viewModel.timesFinished.collectAsStateWithLifecycle()

    /** Libro cuyo cambio de estado (terminado o empezar de nuevo) espera confirmación. */
    var confirming by remember { mutableStateOf<BookEntity?>(null) }

    /** Libro cuyas colecciones se están eligiendo. */
    var choosingCollections by rememberSaveable { mutableStateOf<Long?>(null) }

    /** Libro cuya ubicación se está eligiendo. */
    var movingId by rememberSaveable { mutableStateOf<Long?>(null) }

    val moveToBooks = rememberWithFolder {
        books?.find { it.id == movingId }?.let(viewModel::moveToBooksFolder)
        movingId = null
    }

    /** Libro cuya eliminación espera confirmación. */
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }

    books?.find { it.id == optionsId }?.let { book ->
        BookOptionsSheet(
            book,
            hasFile = book.hasFile(missing),
            timesFinished = timesFinished[book.contentHash] ?: 0,
            collectionNames = collections.orEmpty().filter { group -> group.books.any { it.id == book.id } }.map { it.name },
            suspendedCount = suspendedNotes[book.contentHash]?.size ?: 0,
            onSelect = if (collectionId == null) ({ viewModel.toggleSelection(book.id) }) else null,
            onRemoveFromCollection = collectionId?.let { id -> { viewModel.setInCollection(book, id, inside = false) } },
            onToggleFavorite = { viewModel.setFavorite(book.id, !book.favorite) },
            onChooseCollections = { choosingCollections = book.id },
            onChangeState = { confirming = book },
            onRecoverNotes = { viewModel.askToRecoverNotes(book.id) },
            onMove = { movingId = book.id },
            onDelete = { deletingId = book.id },
            onDismiss = onDismissOptions,
        )
    }
    books?.find { it.id == choosingCollections }?.let { book ->
        CollectionPickerDialog(
            book,
            collections.orEmpty(),
            onSet = { id, inside -> viewModel.setInCollection(book, id, inside) },
            onCreate = { viewModel.addToNewCollection(book, it) },
            onDismiss = { choosingCollections = null },
        )
    }
    moving?.let { MovingDialog(it, onCancel = viewModel::cancelMove) }
    moveReport?.let { MoveReportDialog(it, onDismiss = viewModel::dismissMoveReport) }
    books?.find { it.id == movingId }?.let { book ->
        // Hasta saberlo no se ofrece: así el botón no aparece y desaparece.
        val alreadyInBooks by produceState(initialValue = true, book) { value = viewModel.areInBooksFolder(listOf(book)) }
        MoveBookDialog(
            book,
            onMoveToBooks = moveToBooks.takeUnless { alreadyInBooks },
            onMove = { folder ->
                movingId = null
                viewModel.moveBook(book, folder)
            },
            onDismiss = { movingId = null },
        )
    }
    books?.find { it.id == deletingId }?.let { book ->
        DeleteBookDialog(
            book,
            onConfirm = { alsoExternal ->
                deletingId = null
                viewModel.deleteBook(book, alsoExternal)
            },
            onDismiss = { deletingId = null },
        )
    }
    // Uno a uno: el primero que siga teniendo notas pendientes.
    books?.firstOrNull { it.id in recovering && it.contentHash in suspendedNotes }?.let { book ->
        key(book.id) {
            RecoverNotesDialog(
                book,
                suspendedNotes.getValue(book.contentHash),
                onConfirm = { viewModel.recoverNotes(book.id, it) },
                onPostpone = { viewModel.postponeRecovery(book.id) },
            )
        }
    }
    confirming?.let { book ->
        ReadingStateDialog(
            book,
            onConfirm = {
                confirming = null
                if (book.finishedAt == null) viewModel.markFinished(book.id) else viewModel.restart(book.id) { onOpenBook(book.id) }
            },
            onDismiss = { confirming = null },
        )
    }
}

/** Los avisos breves de [viewModel] (un archivo, una importación, libros añadidos), en la pantalla que esté a la vista. */
@Composable
internal fun LibraryNotices(viewModel: LibraryViewModel, snackbar: SnackbarHostState) {
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val imported by viewModel.imported.collectAsStateWithLifecycle()
    val message = notice?.let { stringResource(it) } ?: imported?.let { pluralStringResource(it.text, it.count, it.count) }
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        snackbar.showSnackbar(message, duration = SnackbarDuration.Long)
        viewModel.onNoticeShown()
    }
}
