package io.github.guscoria.metanoiaatril.ui.settings

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.font.FontStore
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettings
import io.github.guscoria.metanoiaatril.data.settings.ReaderSettingsRepository
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ajustes > Letra (docs/08, M-24). */
@HiltViewModel
class FontsViewModel @Inject constructor(
    private val readerSettings: ReaderSettingsRepository,
    private val fonts: FontStore,
) : ViewModel() {

    /** null hasta leer los guardados. */
    val settings: StateFlow<ReaderSettings?> = readerSettings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val _draft = MutableStateFlow<File?>(null)

    /** Letra elegida, a la espera de que el usuario la añada. */
    val draft: StateFlow<File?> = _draft.asStateFlow()

    private val _failed = MutableStateFlow(false)

    /** El último archivo elegido no sirve o no se pudo guardar. */
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    fun pick(uri: Uri) {
        viewModelScope.launch {
            _draft.value = withContext(Dispatchers.IO) { fonts.draft(uri) }
            _failed.value = _draft.value == null
        }
    }

    fun add(name: String) {
        val file = _draft.value ?: return
        _draft.value = null
        viewModelScope.launch {
            try {
                val id = withContext(Dispatchers.IO) { fonts.keep(file) }
                readerSettings.update { it.withFontName(id, name).withFontPinned(id, pinned = true) }
            } catch (e: IOException) {
                Log.w("FontsViewModel", "No se pudo guardar la letra", e)
                _failed.value = true
            }
        }
    }

    fun discard() {
        _draft.value = null
        viewModelScope.launch(Dispatchers.IO) { fonts.discardDraft() }
    }

    fun dismissFailure() {
        _failed.value = false
    }

    fun update(transform: (ReaderSettings) -> ReaderSettings) {
        viewModelScope.launch { readerSettings.update(transform) }
    }

    /** [replacement]: la letra con la que se sigue leyendo si [id] era la elegida (RF-LECT-006). */
    fun delete(id: String, replacement: String) {
        viewModelScope.launch {
            readerSettings.update { it.withoutFont(id, replacement) }
            withContext(Dispatchers.IO) { fonts.delete(id) }
        }
    }
}
