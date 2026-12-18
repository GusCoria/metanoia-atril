package io.github.guscoria.metanoiaatril.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.FilterOption
import io.github.guscoria.metanoiaatril.data.book.LibraryFacets
import io.github.guscoria.metanoiaatril.data.book.LibraryFilters
import io.github.guscoria.metanoiaatril.data.book.StateFilter
import java.util.Locale

/** Qué filtro de la hoja se quita o se pone. */
enum class FacetKind { AUTHOR, LANGUAGE, PUBLISHER }

/**
 * Bajo la barra: "Filtros" abre la hoja (B-3), los estados se eligen de uno en uno y cada
 * autor, idioma o editorial elegido sale como chip con ✕ para quitarlo (B-7).
 */
@Composable
internal fun FilterRow(
    filters: LibraryFilters,
    collectionName: String?,
    onCloseCollection: () -> Unit,
    onOpenSheet: () -> Unit,
    onToggleFavorites: () -> Unit,
    onToggleState: (StateFilter) -> Unit,
    onToggle: (FacetKind, String) -> Unit,
) {
    val chosen = filters.authors.size + filters.languages.size + filters.publishers.size
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = chosen > 0,
            onClick = onOpenSheet,
            label = { Text(if (chosen > 0) stringResource(R.string.library_filters_count, chosen) else stringResource(R.string.library_filters)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_filter), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
        )
        // Los elegidos, junto a "Filtros": así se ven sin desplazar la fila.
        collectionName?.let { ActiveChip(it, onCloseCollection) }
        filters.authors.forEach { ActiveChip(it) { onToggle(FacetKind.AUTHOR, it) } }
        filters.languages.forEach { ActiveChip(languageName(it)) { onToggle(FacetKind.LANGUAGE, it) } }
        filters.publishers.forEach { ActiveChip(it) { onToggle(FacetKind.PUBLISHER, it) } }
        FilterChip(
            selected = filters.favorites,
            onClick = onToggleFavorites,
            label = { Text(stringResource(R.string.library_filter_favorites)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_favorite), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
        )
        StateFilter.entries.forEach { state ->
            FilterChip(
                selected = filters.state == state,
                onClick = { onToggleState(state) },
                label = { Text(stringResource(state.label)) },
            )
        }
    }
}

@Composable
private fun ActiveChip(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.library_filter_remove, label),
                Modifier.size(InputChipDefaults.IconSize),
            )
        },
    )
}

private val StateFilter.label
    get() = when (this) {
        StateFilter.NOT_STARTED -> R.string.library_filter_not_started
        StateFilter.IN_PROGRESS -> R.string.library_filter_in_progress
        StateFilter.FINISHED -> R.string.library_filter_finished
    }

/** Autor, idioma y editorial con los valores que hay en la biblioteca y su número de libros (B-3..B-6). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(
    facets: LibraryFacets,
    filters: LibraryFilters,
    onToggle: (FacetKind, String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            section(R.string.library_filter_authors, facets.authors, filters.authors, { it }) { onToggle(FacetKind.AUTHOR, it) }
            section(R.string.library_filter_languages, facets.languages, filters.languages, ::languageName) { onToggle(FacetKind.LANGUAGE, it) }
            section(R.string.library_filter_publishers, facets.publishers, filters.publishers, { it }) { onToggle(FacetKind.PUBLISHER, it) }
        }
    }
}

private fun LazyListScope.section(
    title: Int,
    options: List<FilterOption>,
    chosen: Set<String>,
    label: (String) -> String,
    onToggle: (String) -> Unit,
) {
    // Una sección sin valores no se muestra (B-9).
    if (options.isEmpty()) return
    item(key = "title-$title") {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
        )
    }
    items(options, key = { "$title-${it.value}" }) { option ->
        val checked = option.value in chosen
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle(option.value) })
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
            Text(stringResource(R.string.library_filter_option, label(option.value), option.count), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** "es" → "Español" (B-6); si Android no conoce el código, se muestra tal cual. */
internal fun languageName(code: String): String {
    val spanish = Locale.forLanguageTag("es")
    val name = Locale.forLanguageTag(code).getDisplayLanguage(spanish)
    return if (name.isBlank()) code else name.replaceFirstChar { it.titlecase(spanish) }
}
