package io.github.guscoria.metanoiaatril.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.backup.BackupFolder
import io.github.guscoria.metanoiaatril.data.backup.BackupStore
import io.github.guscoria.metanoiaatril.data.settings.BookDestination
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.tts.TtsController
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val readerSettings: ReaderSettingsRepository,
    private val storageSettings: StorageSettings,
    private val ttsController: TtsController,
    backupStore: BackupStore,
) : ViewModel() {

    /** null hasta leer el guardado. */
    val theme: StateFlow<ReaderTheme?> = readerSettings.settings.map { it.theme }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** null hasta leer el guardado. */
    val touchSounds: StateFlow<Boolean?> = readerSettings.settings.map { it.touchSounds }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setTouchSounds(enabled: Boolean) {
        viewModelScope.launch { readerSettings.update { it.copy(touchSounds = enabled) } }
    }

    /** null hasta leer los guardados. */
    val readingClockManual: StateFlow<Boolean?> = readerSettings.settings.map { it.readingClockManual }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val listeningClockManual: StateFlow<Boolean?> = readerSettings.settings.map { it.listeningClockManual }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val sumListening: StateFlow<Boolean?> = readerSettings.settings.map { it.sumListening }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setSumListening(sum: Boolean) {
        viewModelScope.launch { readerSettings.update { it.copy(sumListening = sum) } }
    }

    fun setReadingClockManual(manual: Boolean) {
        viewModelScope.launch { readerSettings.update { it.copy(readingClockManual = manual) } }
    }

    fun setListeningClockManual(manual: Boolean) {
        viewModelScope.launch { readerSettings.update { it.copy(listeningClockManual = manual) } }
    }

    /** Para Ajustes, Voz y Letra. null hasta leer los guardados. */
    val settings: StateFlow<ReaderSettings?> = readerSettings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { readerSettings.update(transform) }
    }

    /** Un libro puede seguir sonando fuera del lector: se pausa para que no se mezcle con la prueba de una voz. */
    fun pauseListening() = ttsController.pause()

    val destination: StateFlow<BookDestination?> = storageSettings.destination
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** null hasta leer la carpeta. */
    val backups: StateFlow<BackupFolder?> = backupStore.folder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setTheme(theme: ReaderTheme) {
        viewModelScope.launch { readerSettings.update { it.copy(theme = theme) } }
    }

    fun setDestination(destination: BookDestination) {
        viewModelScope.launch { storageSettings.setDestination(destination) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
