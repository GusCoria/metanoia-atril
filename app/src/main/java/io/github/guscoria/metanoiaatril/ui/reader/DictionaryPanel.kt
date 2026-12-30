package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.dictionary.languageCode
import io.github.guscoria.metanoiaatril.data.dictionary.searchKeys
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.library.languageName
import io.github.guscoria.metanoiaatril.ui.theme.textScale

/**
 * Lo que dice el diccionario de [text], sin salir de la página (RF-DIC-007). [book]: la huella del archivo del libro;
 * [declaredLanguage]: el idioma que dice, si lo dice. Si no, se busca en el del teléfono, como hace la voz.
 */
@Composable
internal fun DictionaryPanel(
    text: String,
    book: String,
    declaredLanguage: String?,
    side: Boolean,
    onOtherApp: () -> Unit,
    onOpenDictionaries: () -> Unit,
    onDismiss: () -> Unit,
) {
    val viewModel = hiltViewModel<DictionaryViewModel>()
    val language = declaredLanguage ?: languageCode(LocalLocale.current.platformLocale.language)
    // «Buscar en inglés»: solo para esta palabra.
    var once by remember(text) { mutableStateOf<String?>(null) }
    val lookup by produceState<Lookup?>(null, text, book, language, once) {
        viewModel.lookUp(text, book, language, once).collect { value = it }
    }
    fun choose(chosen: String) {
        once = null
        viewModel.choose(book, chosen)
    }
    // Un aviso ocupa lo que necesite, para que sus botones no queden escondidos. Las definiciones, media pantalla; más con
    // letra grande: si no, la palabra y el pie no les dejaban sitio.
    val isMessage = lookup?.entries?.isEmpty() ?: (lookup != null)
    val height = if (isMessage) PANEL_MAX_HEIGHT_FRACTION else (PANEL_HEIGHT_FRACTION * textScale()).coerceIn(PANEL_HEIGHT_FRACTION, PANEL_MAX_HEIGHT_FRACTION)
    // Al pasar de un aviso a las definiciones, sin que la hoja se quede alta un momento.
    key(height) {
        ReaderSheet(title = null, onDismiss, height, side, expandable = true) { tall ->
            // Para TalkBack, la palabra antes que el asa, que dice «Cerrar».
            val first = Modifier.semantics {
                isTraversalGroup = true
                traversalIndex = -1f
            }
            // Al cambiar de idioma, desde el principio.
            val list = key(lookup?.language) { rememberLazyListState() }
            LazyColumn(first.weight(1f, fill = tall).fillMaxWidth(), list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                val found = lookup
                when {
                    found == null -> item { Title(text) }
                    found.dictionary == null -> missing(text, found, declaredLanguage != null, onOpenDictionaries, onChoose = ::choose)
                    else -> {
                        val entries = found.entries
                        item {
                            val word = entries?.firstOrNull()?.word
                            // «Buscaste «peeped»»: el diccionario trae esa forma y lleva a otra palabra (docs/13, D-3).
                            Title(word ?: AnnotatedString(text), searched = text.takeIf { word != null && searchKeys(word.text).none(searchKeys(text)::contains) })
                        }
                        when {
                            entries == null -> item {
                                Message {
                                    Text(stringResource(R.string.dictionary_unreadable))
                                    InstallButton(onOpenDictionaries)
                                }
                            }
                            entries.isEmpty() -> item {
                                Message {
                                    // Al cambiar de idioma, TalkBack lo dice aunque el foco esté en otro sitio.
                                    Text(stringResource(R.string.dictionary_not_found), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                    found.otherLanguages.forEach { other ->
                                        OutlinedButton(onClick = { once = other }) { Text(stringResource(R.string.dictionary_search_in, inText(other))) }
                                    }
                                }
                            }
                            else -> entries.forEachIndexed { i, entry -> entry(entry, first = i == 0) }
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { lookup?.let { Source(it, declaredLanguage, onChoose = ::choose) } }
                TextButton(onClick = onOtherApp) {
                    Icon(painterResource(R.drawable.ic_share), contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
                    Text(stringResource(R.string.selection_other_app))
                }
            }
        }
    }
}

/** No hay diccionario en el que buscar: dice por qué y qué se puede hacer. */
private fun LazyListScope.missing(text: String, lookup: Lookup, declared: Boolean, onOpenDictionaries: () -> Unit, onChoose: (String) -> Unit) {
    val definitions = lookup.installed.filter { it.givesDefinitions }
    when {
        lookup.installed.isEmpty() -> message(R.string.dictionaries_empty_title) {
            Text(stringResource(R.string.dictionary_none_body))
            InstallButton(onOpenDictionaries)
        }
        definitions.isEmpty() -> message(R.string.dictionary_only_translation_title) {
            Text(stringResource(R.string.dictionary_only_translation))
            InstallButton(onOpenDictionaries)
        }
        definitions.any { it.from == lookup.language } -> message(R.string.dictionary_file_missing) {
            Text(stringResource(R.string.dictionary_none_body))
            InstallButton(onOpenDictionaries)
        }
        else -> {
            item { Title(text) }
            item {
                Message {
                    Text(stringResource(if (declared) R.string.dictionary_no_language else R.string.dictionary_no_language_undeclared, inText(lookup.language)))
                    InstallButton(onOpenDictionaries)
                    // Por si el libro dice mal su idioma (docs/13, D-10).
                    lookup.otherLanguages.forEach { other ->
                        OutlinedButton(onClick = { onChoose(other) }) { Text(stringResource(R.string.dictionary_use_in_book, inText(other))) }
                    }
                }
            }
        }
    }
}

/** De dónde sale la definición: el idioma y el diccionario. Con más de un idioma, se toca para cambiarlo en este libro. */
@Composable
private fun Source(lookup: Lookup, declaredLanguage: String?, onChoose: (String) -> Unit) {
    val dictionary = lookup.dictionary ?: return
    var choosing by remember { mutableStateOf(false) }
    val click = if (lookup.otherLanguages.isEmpty()) Modifier else Modifier.clickable(onClickLabel = stringResource(R.string.dictionary_change_language), role = Role.DropdownList) { choosing = true }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.then(click).heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(languageName(lookup.language), style = MaterialTheme.typography.labelLarge)
            if (lookup.otherLanguages.isNotEmpty()) Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, Modifier.size(18.dp))
        }
        Text(
            dictionary.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    DropdownMenu(
        choosing,
        onDismissRequest = { choosing = false },
        // Con el color de siempre se confundía con el panel en los temas oscuros.
        containerColor = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) { Label(R.string.dictionary_in_this_book) }
        (lookup.otherLanguages + lookup.language).sortedBy(::languageName).forEach { code ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(code == lookup.bookLanguage, role = Role.RadioButton) {
                        choosing = false
                        onChoose(code)
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = code == lookup.bookLanguage, onClick = null)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(languageName(code), style = MaterialTheme.typography.bodyLarge)
                    if (code == declaredLanguage) {
                        Text(
                            stringResource(R.string.dictionary_declared),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** «inglés», en mitad de una frase. */
private fun inText(language: String) = languageName(language).lowercase()

private fun LazyListScope.message(title: Int, content: @Composable () -> Unit) {
    item { Title(stringResource(title)) }
    item { Message(content) }
}

@Composable
private fun Message(content: @Composable () -> Unit) =
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }

@Composable
private fun InstallButton(onClick: () -> Unit) = Button(onClick = onClick) { Text(stringResource(R.string.dictionary_install_one)) }

@Composable
private fun Title(text: String) = Title(AnnotatedString(text))

/** La palabra, con la garza (docs/diseno/DISENO.md). */
@Composable
private fun Title(word: AnnotatedString, searched: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(word, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            if (searched != null) {
                Text(
                    stringResource(R.string.dictionary_searched, searched),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Bird(R.drawable.ave_garza, 62.dp)
    }
}

/** La primera lleva la palabra arriba, junto a la garza. */
private fun LazyListScope.entry(entry: ShownEntry, first: Boolean) {
    if (!first) {
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(entry.word, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
    }
    if (entry.lines.isEmpty()) item { Message { Text(stringResource(R.string.dictionary_unsupported)) } }
    items(entry.lines) { EntryLineRow(it) }
}

@Composable
private fun EntryLineRow(line: EntryLine) {
    val style = MaterialTheme.typography
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // El número y su texto, de una vez para TalkBack.
    Row(Modifier.semantics(mergeDescendants = true) {}.padding(start = (LEVEL_INDENT * (line.level - 1).coerceIn(0, MAX_INDENTED_LEVELS)).dp, top = line.kind.space)) {
        line.marker?.let { Text(it, Modifier.widthIn(min = 24.dp * textScale()), style = style.bodyLarge) }
        when (line.kind) {
            // Algunas traen veinte, una por acento: basta con las que caben en un renglón.
            LineKind.PRONUNCIATION -> Text(line.text, style = style.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LineKind.CATEGORY -> Text(line.text, style = style.bodyMedium, color = muted, fontStyle = FontStyle.Italic)
            LineKind.SENSE -> Text(line.text, style = style.bodyLarge)
            LineKind.NOTE -> Text(line.text, style = style.bodySmall, color = muted)
        }
    }
}

private val LineKind.space
    get() = when (this) {
        LineKind.NOTE -> 0.dp
        LineKind.CATEGORY -> 8.dp
        else -> 4.dp
    }

private const val PANEL_HEIGHT_FRACTION = 0.45f
private const val PANEL_MAX_HEIGHT_FRACTION = 0.8f
private const val LEVEL_INDENT = 16
private const val MAX_INDENTED_LEVELS = 4
