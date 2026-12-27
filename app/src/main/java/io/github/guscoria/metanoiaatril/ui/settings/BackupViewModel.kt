package io.github.guscoria.metanoiaatril.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.backup.AutomaticBackups
import io.github.guscoria.metanoiaatril.data.backup.BackupFile
import io.github.guscoria.metanoiaatril.data.backup.BackupFolder
import io.github.guscoria.metanoiaatril.data.backup.BackupNotice
import io.github.guscoria.metanoiaatril.data.backup.BackupStore
import io.github.guscoria.metanoiaatril.data.backup.BookProgress
import io.github.guscoria.metanoiaatril.data.backup.BooksToBackUp
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PasswordStep { NONE, ASKING, SAVING }

/** Ajustes > Copias de seguridad (docs/12). */
@HiltViewModel
class BackupViewModel @Inject constructor(private val backups: BackupStore, private val automatic: AutomaticBackups) : ViewModel() {

    /** null hasta leer la carpeta. */
    val folder: StateFlow<BackupFolder?> = backups.folder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val creating: StateFlow<Boolean> = backups.creating

    val progress: StateFlow<BookProgress?> = backups.progress

    /** «Incluir los libros»; null hasta leerlo. */
    val includeBooks: StateFlow<Boolean?> = backups.includeBooks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    /** «Guardarlas también en la carpeta»; null hasta leerlo. */
    val automaticInFolder: StateFlow<Boolean?> = automatic.inFolder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    fun setAutomaticInFolder(enabled: Boolean) {
        viewModelScope.launch { automatic.setInFolder(enabled) }
    }

    /** null hasta calcularlo. */
    val books: StateFlow<BooksToBackUp?> = backups.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    fun setIncludeBooks(include: Boolean) {
        viewModelScope.launch { backups.setIncludeBooks(include) }
    }

    /** null hasta leerlo. */
    val hasPassword: StateFlow<Boolean?> = backups.hasPassword.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val _password = MutableStateFlow(PasswordStep.NONE)

    /** La ventana de la contraseña. */
    val password: StateFlow<PasswordStep> = _password.asStateFlow()

    fun askPassword(ask: Boolean) {
        _password.value = if (ask) PasswordStep.ASKING else PasswordStep.NONE
    }

    /** La ventana sigue abierta hasta que está puesta: así no se crea antes una copia sin ella. */
    fun setPassword(password: String) {
        if (!_password.compareAndSet(PasswordStep.ASKING, PasswordStep.SAVING)) return
        viewModelScope.launch {
            backups.setPassword(password)
            _password.value = PasswordStep.NONE
        }
    }

    fun removePassword() {
        viewModelScope.launch { backups.setPassword(null) }
    }

    val notice: StateFlow<BackupNotice?> = backups.notice

    fun create() = backups.create()

    fun cancel() = backups.cancel()

    fun delete(copy: BackupFile) {
        viewModelScope.launch { backups.delete(copy) }
    }

    suspend fun read(copy: BackupFile, target: File): Boolean = backups.read(copy, target)

    fun shared(copy: BackupFile) {
        viewModelScope.launch { backups.shared(copy) }
    }

    fun dismissNotice() = backups.dismissNotice()
}
