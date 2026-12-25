package io.github.guscoria.metanoiaatril.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.backup.BackupFile
import io.github.guscoria.metanoiaatril.data.backup.BackupFolder
import io.github.guscoria.metanoiaatril.data.backup.BackupNotice
import io.github.guscoria.metanoiaatril.data.backup.BackupStore
import io.github.guscoria.metanoiaatril.data.backup.BookProgress
import io.github.guscoria.metanoiaatril.data.backup.BooksToBackUp
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ajustes > Copias de seguridad (docs/12). */
@HiltViewModel
class BackupViewModel @Inject constructor(private val backups: BackupStore) : ViewModel() {

    /** null hasta leer la carpeta. */
    val folder: StateFlow<BackupFolder?> = backups.folder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val creating: StateFlow<Boolean> = backups.creating

    val progress: StateFlow<BookProgress?> = backups.progress

    /** «Incluir los libros»; null hasta leerlo. */
    val includeBooks: StateFlow<Boolean?> = backups.includeBooks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    /** null hasta calcularlo. */
    val books: StateFlow<BooksToBackUp?> = backups.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    fun setIncludeBooks(include: Boolean) {
        viewModelScope.launch { backups.setIncludeBooks(include) }
    }

    val notice: StateFlow<BackupNotice?> = backups.notice

    fun create() = backups.create()

    fun cancel() = backups.cancel()

    fun delete(copy: BackupFile) {
        viewModelScope.launch { backups.delete(copy) }
    }

    suspend fun read(copy: BackupFile, target: File): Boolean = backups.read(copy, target)

    fun dismissNotice() = backups.dismissNotice()
}
