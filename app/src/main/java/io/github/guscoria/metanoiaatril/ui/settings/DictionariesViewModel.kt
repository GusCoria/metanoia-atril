package io.github.guscoria.metanoiaatril.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.dictionary.Dictionary
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryDraft
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryException
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryProblem
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryStore
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Por dónde va la instalación de un diccionario. */
sealed interface DictionaryStep {
    data object Reading : DictionaryStep

    /** Leído: falta que el usuario confirme el idioma. */
    data class Confirm(val draft: DictionaryDraft) : DictionaryStep

    /** Ya está instalado [old], con el mismo nombre e idioma. */
    data class Replace(val draft: DictionaryDraft, val language: String, val old: Dictionary) : DictionaryStep

    data class Installing(val draft: DictionaryDraft, val words: Int) : DictionaryStep

    data class Failed(val problem: DictionaryProblem) : DictionaryStep
}

/** Ajustes > Diccionarios (docs/13). */
@HiltViewModel
class DictionariesViewModel @Inject constructor(private val store: DictionaryStore) : ViewModel() {

    /** null hasta leer la lista. */
    val dictionaries: StateFlow<List<Dictionary>?> = store.dictionaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val _step = MutableStateFlow<DictionaryStep?>(null)

    /** null si no se está instalando ninguno. */
    val step: StateFlow<DictionaryStep?> = _step.asStateFlow()

    private var job: Job? = null

    fun pick(uri: Uri) = run(DictionaryStep.Reading) { _step.value = DictionaryStep.Confirm(store.draft(uri)) }

    fun confirm(draft: DictionaryDraft, language: String) {
        viewModelScope.launch {
            val old = store.dictionaries.first().firstOrNull { it.isSameAs(draft.name, language, language) && !it.missing }
            if (old == null) install(draft, language) else _step.value = DictionaryStep.Replace(draft, language, old)
        }
    }

    fun install(draft: DictionaryDraft, language: String) = run(DictionaryStep.Installing(draft, 0)) {
        store.install(draft, language) { _step.value = DictionaryStep.Installing(draft, it) }
        _step.value = null
    }

    /** En cualquier paso: no queda nada a medias. */
    fun cancel() {
        val running = job
        running?.cancel()
        viewModelScope.launch {
            running?.join()
            _step.value = null
            store.discard()
        }
    }

    fun activate(id: String) {
        viewModelScope.launch { store.activate(id) }
    }

    fun delete(ids: Set<String>) {
        viewModelScope.launch { store.delete(ids) }
    }

    private fun run(first: DictionaryStep, action: suspend () -> Unit) {
        _step.value = first
        job = viewModelScope.launch {
            try {
                action()
            } catch (e: DictionaryException) {
                _step.value = DictionaryStep.Failed(e.problem)
            }
        }
    }
}
