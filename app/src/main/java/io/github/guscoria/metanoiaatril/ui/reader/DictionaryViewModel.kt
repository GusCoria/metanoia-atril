package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.dictionary.Dictionary
import io.github.guscoria.metanoiaatril.data.dictionary.DictionaryStore
import io.github.guscoria.metanoiaatril.data.dictionary.inUse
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
 * Lo que enseña el panel. [bookLanguage]: en el que se busca en este libro; [language], en el que se ha buscado esta vez.
 * [entries]: vacía si la palabra no está, y null si no hay diccionario o su archivo no se pudo leer.
 */
internal data class Lookup(val installed: List<Dictionary>, val bookLanguage: String, val language: String, val entries: List<ShownEntry>? = null) {
    val dictionary = installed.inUse().firstOrNull { it.from == language }

    /** Los otros idiomas en los que se puede buscar. */
    val otherLanguages = installed.inUse().map { it.from } - language
}

internal data class ShownEntry(val word: AnnotatedString, val lines: List<EntryLine>)

/** En el idioma del diccionario: si no, TalkBack lee una definición en inglés con la voz de español. */
private fun AnnotatedString.spokenIn(language: String): AnnotatedString =
    buildAnnotatedString { withStyle(SpanStyle(localeList = LocaleList(language))) { append(this@spokenIn) } }

/** El panel «Diccionario» del lector (docs/13). */
@HiltViewModel
internal class DictionaryViewModel @Inject constructor(private val store: DictionaryStore) : ViewModel() {

    /**
     * Busca [text] en el diccionario del idioma del libro: el que se eligió para [book] (la huella de su archivo) o, si no,
     * [language]. Con [once], solo esta vez, en ese otro idioma. Vuelve a buscar si algo cambia.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun lookUp(text: String, book: String, language: String, once: String?): Flow<Lookup> = combine(store.dictionaries, store.bookLanguages) { all, chosen ->
        fun usable(code: String?) = code?.takeIf { all.inUse().any { dictionary -> dictionary.from == it } }
        val bookLanguage = usable(chosen[book]) ?: language
        Lookup(all, bookLanguage, usable(once) ?: bookLanguage)
    }.distinctUntilChanged().mapLatest { lookup ->
        val entries = lookup.dictionary?.let { store.search(it, text) }
        lookup.copy(
            entries = entries?.map { (word, parts) ->
                ShownEntry(AnnotatedString(word).spokenIn(lookup.language), entryLines(parts).map { it.copy(text = it.text.spokenIn(lookup.language)) })
            },
        )
    }.flowOn(Dispatchers.Default)

    /** Si se ofrece buscar [text]. */
    suspend fun offers(text: String): Boolean = store.offers(text)

    /** Desde ahora, en [book] se busca en [language] (docs/13, D-10). */
    fun choose(book: String, language: String) {
        viewModelScope.launch { store.chooseLanguage(book, language) }
    }
}
