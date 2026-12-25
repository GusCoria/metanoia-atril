package io.github.guscoria.metanoiaatril.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R

/** Nombre con casilla, para elegir etiquetas o colecciones. [count]: cuántos hay, al final de la fila. */
@Composable
internal fun NameCheckRow(name: String, checked: Boolean, detail: String? = null, count: Int? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, Modifier.padding(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (count != null) Text(count.toString(), Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Campo para crear una etiqueta o colección; [onAdd] recibe el nombre tal como se escribió. */
@Composable
internal fun NewNameField(hint: String, addLabel: String, maxChars: Int, onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val add = {
        onAdd(name)
        name = ""
    }
    OutlinedTextField(
        value = name,
        onValueChange = { name = it.replace('\n', ' ').take(maxChars) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(hint) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        trailingIcon = {
            IconButton(onClick = add, enabled = name.isNotBlank()) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = addLabel)
            }
        },
    )
}
