package io.github.guscoria.metanoiaatril.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.dictionary.Dictionary
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryStore
import io.github.guscoria.metanoiaatril.data.dictionary.offeredFor
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

/**
 * Lo que enseña el panel del diccionario. [chosen]: null si no hay ninguno que consultar; con [installed], porque les falta el
 * archivo. [entries]: vacía si la palabra no está, y null si el archivo no se pudo leer.
 */
internal data class Lookup(val offered: List<Dictionary>, val chosen: Dictionary?, val installed: Boolean, val entries: List<ShownEntry>?)

internal data class ShownEntry(val word: String, val lines: List<EntryLine>)

/** El panel «Diccionario» del lector (docs/13, etapa 2). */
@HiltViewModel
internal class DictionaryViewModel @Inject constructor(private val store: DictionaryStore) : ViewModel() {

    /** Busca [text] en el diccionario que toca para un libro en [language]; otra vez, si se elige otro. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun lookUp(text: String, language: String): Flow<Lookup> = combine(store.dictionaries, store.lastPairs) { all, lastPairs ->
        val offered = all.offeredFor(language)
        Lookup(offered, offered.firstOrNull { it.pair == lastPairs[language] } ?: offered.firstOrNull(), all.isNotEmpty(), null)
    }.distinctUntilChanged().mapLatest { lookup ->
        val entries = lookup.chosen?.let { store.search(it, text) }
        lookup.copy(entries = entries?.map { ShownEntry(it.word, entryLines(it.parts)) })
    }.flowOn(Dispatchers.Default)

    fun choose(dictionary: Dictionary, language: String) {
        viewModelScope.launch { store.rememberPair(language, dictionary.pair) }
    }
}
