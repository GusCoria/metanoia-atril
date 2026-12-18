package io.github.guscoria.metanoiaatril.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.TagWithCount
import io.github.guscoria.metanoiaatril.data.note.TAG_MAX_CHARS

/** Etiquetas de una nota, sin colores (RF-NOT-013). */
@Composable
internal fun TagChips(names: List<String>, modifier: Modifier = Modifier) {
    if (names.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        names.forEach { name ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(name, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * Poner y quitar etiquetas a una nota (docs/10, N-8): todas en orden alfabético con casillas, y un campo para crear
 * una nueva, que queda puesta. Cada cambio se guarda al momento.
 */
@Composable
internal fun TagPickerDialog(viewModel: NoteViewModel, onDismiss: () -> Unit) {
    val tags by viewModel.allTags.collectAsStateWithLifecycle()
    val card by viewModel.card.collectAsStateWithLifecycle()
    val selected = card?.tags.orEmpty().map { it.tagId }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tags_title)) },
        text = {
            Column {
                NewTagField(viewModel::addNewTag)
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                    items(tags, key = { it.id }) { tag ->
                        TagCheckRow(tag.name, tag.id in selected) { viewModel.setTag(tag.id, it) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.tags_done)) } },
    )
}

/** Etiquetas de Mis notas: tocar una filtra por ella; el icono la elimina, con Deshacer (RF-NOT-013, N-8). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TagsSheet(tags: List<TagWithCount>, onSelect: (Long) -> Unit, onDelete: (Long) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.tags_title),
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        if (tags.isEmpty()) {
            Text(
                stringResource(R.string.tags_none),
                Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn {
            items(tags, key = { it.id }) { tag ->
                ListItem(
                    headlineContent = { Text(tag.name) },
                    supportingContent = { Text(pluralStringResource(R.plurals.tags_notes, tag.notes, tag.notes)) },
                    trailingContent = {
                        IconButton(onClick = { onDelete(tag.id) }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.tags_delete, tag.name))
                        }
                    },
                    modifier = Modifier.clickable { onSelect(tag.id) },
                )
            }
        }
    }
}

@Composable
private fun TagCheckRow(name: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, Modifier.padding(12.dp))
        Text(name, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Campo para crear una etiqueta; [onAdd] recibe el nombre tal como se escribió. */
@Composable
private fun NewTagField(onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val add = {
        onAdd(name)
        name = ""
    }
    OutlinedTextField(
        value = name,
        onValueChange = { name = it.replace('\n', ' ').take(TAG_MAX_CHARS) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.tags_new_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        trailingIcon = {
            IconButton(onClick = add, enabled = name.isNotBlank()) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.tags_add))
            }
        },
    )
}

/**
 * Etiquetar varias notas (RF-NOT-020): Agregar conserva las que tenían; Reemplazar deja solo las elegidas. Una etiqueta
 * nueva se crea al momento y queda marcada.
 */
@Composable
internal fun BatchTagDialog(
    tags: List<TagWithCount>,
    onCreate: (name: String, onCreated: (Long) -> Unit) -> Unit,
    onApply: (tagIds: Set<Long>, replace: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(setOf<Long>()) }
    var replace by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notes_tag_selected)) },
        text = {
            Column {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    listOf(false to R.string.tags_mode_add, true to R.string.tags_mode_replace).forEachIndexed { index, (value, label) ->
                        SegmentedButton(
                            selected = replace == value,
                            onClick = { replace = value },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(stringResource(label)) }
                    }
                }
                NewTagField { name -> onCreate(name) { id -> chosen = chosen + id } }
                LazyColumn(Modifier.heightIn(max = 280.dp).padding(top = 8.dp)) {
                    items(tags, key = { it.id }) { tag ->
                        TagCheckRow(tag.name, tag.id in chosen) { on -> chosen = if (on) chosen + tag.id else chosen - tag.id }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(chosen, replace)
                    onDismiss()
                },
                enabled = chosen.isNotEmpty(),
            ) { Text(stringResource(R.string.tags_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Quitar etiquetas a varias notas: solo se ofrecen las que tiene alguna de ellas (RF-NOT-020). */
@Composable
internal fun RemoveTagsDialog(tags: List<TagWithCount>, onRemove: (Set<Long>) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(setOf<Long>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notes_untag_selected)) },
        text = {
            if (tags.isEmpty()) {
                Text(stringResource(R.string.tags_none_in_selection))
            } else {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(tags, key = { it.id }) { tag ->
                        TagCheckRow(tag.name, tag.id in chosen) { on -> chosen = if (on) chosen + tag.id else chosen - tag.id }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRemove(chosen)
                    onDismiss()
                },
                enabled = chosen.isNotEmpty(),
            ) { Text(stringResource(R.string.tags_remove)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Barra superior mientras hay notas seleccionadas: cuántas, cerrar la selección y las acciones por lote. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionBar(count: Int, onClose: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    TopAppBar(
        title = { Text(pluralStringResource(R.plurals.notes_selected, count, count)) },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.notes_selection_close))
            }
        },
        actions = actions,
    )
}
