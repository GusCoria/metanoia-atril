package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.dictionary.searchKeys
import io.github.guscoria.metanoiaatril.data.dictionary.wordCount
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.settings.pairName
import io.github.guscoria.metanoiaatril.ui.theme.textScale

/** Lo que dice el diccionario de [text], sin salir de la página (RF-DIC-007). [language]: el idioma del libro. */
@Composable
internal fun DictionaryPanel(
    text: String,
    language: String,
    side: Boolean,
    onOtherApp: () -> Unit,
    onOpenDictionaries: () -> Unit,
    onDismiss: () -> Unit,
) {
    val viewModel = hiltViewModel<DictionaryViewModel>()
    val words = wordCount(text)
    val lookup by produceState<Lookup?>(null, text, language) {
        if (words <= MAX_WORDS) viewModel.lookUp(text, language).collect { value = it }
    }
    // Con letra grande, más alto: si no, la palabra y los diccionarios no dejaban sitio a la traducción.
    val height = (PANEL_HEIGHT_FRACTION * textScale()).coerceIn(PANEL_HEIGHT_FRACTION, PANEL_MAX_HEIGHT_FRACTION)
    ReaderSheet(onDismiss, height, side, expandable = true) { tall ->
        LazyColumn(Modifier.weight(1f, fill = tall).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
            val found = lookup
            when {
                words > MAX_WORDS -> message(R.string.dictionary_too_long_title) {
                    Text(pluralStringResource(R.plurals.dictionary_too_long, words, words))
                }
                found == null -> item { Title(text) }
                found.chosen == null -> message(if (found.installed) R.string.dictionary_file_missing else R.string.dictionaries_empty_title) {
                    Text(stringResource(R.string.dictionary_none_body))
                    InstallButton(onOpenDictionaries)
                }
                else -> {
                    val entries = found.entries
                    item {
                        val word = entries?.firstOrNull()?.word
                        // «Buscaste «peeped»»: el diccionario trae esa forma y lleva a otra palabra (docs/13, D-3).
                        Title(word ?: text, searched = text.takeIf { word != null && searchKeys(word).none(searchKeys(text)::contains) })
                    }
                    if (found.offered.size > 1) {
                        item {
                            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                found.offered.forEach { dictionary ->
                                    FilterChip(
                                        selected = dictionary.id == found.chosen.id,
                                        onClick = { viewModel.choose(dictionary, language) },
                                        label = { Text(dictionary.pairName()) },
                                    )
                                }
                            }
                        }
                    }
                    when {
                        entries == null -> item {
                            Message {
                                Text(stringResource(R.string.dictionary_unreadable))
                                InstallButton(onOpenDictionaries)
                            }
                        }
                        entries.isEmpty() -> item { Message { Text(stringResource(R.string.dictionary_not_found)) } }
                        else -> entries.forEachIndexed { i, entry -> entry(entry, first = i == 0) }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 20.dp))
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                lookup?.chosen?.name.orEmpty(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onOtherApp) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
                Text(stringResource(R.string.selection_other_app))
            }
        }
    }
}

private fun LazyListScope.message(title: Int, content: @Composable () -> Unit) {
    item { Title(stringResource(title)) }
    item { Message(content) }
}

@Composable
private fun Message(content: @Composable () -> Unit) =
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }

@Composable
private fun InstallButton(onClick: () -> Unit) = Button(onClick = onClick) { Text(stringResource(R.string.dictionary_install_one)) }

/** La palabra, con la garza (docs/diseno/DISENO.md). */
@Composable
private fun Title(word: String, searched: String? = null) {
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
    Row(Modifier.padding(start = (LEVEL_INDENT * (line.level - 1).coerceIn(0, MAX_INDENTED_LEVELS)).dp, top = if (line.kind == LineKind.NOTE) 0.dp else 4.dp)) {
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

/** docs/03, §4: para una frase está «Otra app». */
private const val MAX_WORDS = 3
private const val PANEL_HEIGHT_FRACTION = 0.45f
private const val PANEL_MAX_HEIGHT_FRACTION = 0.8f
private const val LEVEL_INDENT = 16
private const val MAX_INDENTED_LEVELS = 4
