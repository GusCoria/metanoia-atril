package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.tts.CUSTOM_SLEEP_MINUTES
import io.github.guscoria.metanoiaatril.tts.SleepLimit
import io.github.guscoria.metanoiaatril.tts.sleepMinutesOrNull
import io.github.guscoria.metanoiaatril.ui.textFlush

/** Temporizador (RF-TTS-007), en la misma hoja que «Aa» y el índice (docs/08, M-34). Elegir uno la cierra. */
@Composable
internal fun SleepPanel(listen: ListenControls, onDismiss: () -> Unit) {
    var writing by rememberSaveable { mutableStateOf(false) }
    val choose = { limit: SleepLimit? ->
        listen.onSleepLimit(limit)
        onDismiss()
    }
    ReaderSheet(stringResource(R.string.sleep_timer_title), onDismiss, SLEEP_MAX_HEIGHT_FRACTION) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
            Text(
                stringResource(R.string.sleep_timer_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
            )
            listen.sleepLimit?.let {
                Text(sleepStatus(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SLEEP_MINUTES.forEach { minutes ->
                    FilterChip(
                        selected = false,
                        onClick = { choose(SleepLimit.Minutes(minutes)) },
                        label = { Text(stringResource(R.string.sleep_timer_minutes, minutes)) },
                    )
                }
                FilterChip(selected = false, onClick = { writing = true }, label = { Text(stringResource(R.string.sleep_timer_other)) })
                FilterChip(
                    selected = listen.sleepLimit == SleepLimit.EndOfChapter,
                    onClick = { choose(SleepLimit.EndOfChapter) },
                    label = { Text(stringResource(R.string.sleep_timer_chapter)) },
                )
            }
            if (listen.sleepLimit != null) {
                TextButton(onClick = { choose(null) }, Modifier.textFlush()) { Text(stringResource(R.string.sleep_timer_off)) }
            }
        }
    }
    if (writing) {
        SleepMinutesDialog(
            initial = listen.customSleepMinutes,
            onSet = {
                listen.onCustomSleep(it)
                onDismiss()
            },
            onDismiss = { writing = false },
        )
    }
}

/** Lo que queda, con palabras. */
@Composable
internal fun sleepStatus(limit: SleepLimit): String = when (limit) {
    SleepLimit.EndOfChapter -> stringResource(R.string.sleep_timer_active_chapter)
    is SleepLimit.Minutes -> stringResource(R.string.sleep_timer_active_minutes, limit.left)
}

/** «Otro tiempo…»: los minutos se escriben (docs/08, M-33) y avisa si no valen (M-39). */
@Composable
private fun SleepMinutesDialog(initial: Int, onSet: (Int) -> Unit, onDismiss: () -> Unit) {
    // Con el número anterior seleccionado: escribir lo sustituye.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val text = initial.toString()
        mutableStateOf(TextFieldValue(text, TextRange(0, text.length)))
    }
    val minutes = sleepMinutesOrNull(field.text)
    val invalid = minutes == null && field.text.isNotEmpty()
    val hint = stringResource(
        if (invalid) R.string.sleep_timer_other_invalid else R.string.sleep_timer_other_range,
        CUSTOM_SLEEP_MINUTES.first,
        CUSTOM_SLEEP_MINUTES.last,
    )
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_timer_title)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { if (it.text.length <= 3 && it.text.all(Char::isDigit)) field = it },
                label = { Text(stringResource(R.string.sleep_timer_other_label)) },
                // TalkBack recibe el aviso como error del campo; sin quitarlo de aquí, lo leería dos veces.
                supportingText = { Text(hint, if (invalid) Modifier.clearAndSetSemantics {} else Modifier) },
                isError = invalid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { minutes?.let(onSet) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { if (invalid) error(hint) },
            )
        },
        confirmButton = { TextButton(onClick = { minutes?.let(onSet) }, enabled = minutes != null) { Text(stringResource(R.string.action_accept)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val SLEEP_MINUTES = listOf(15, 30, 45, 60)

private const val SLEEP_MAX_HEIGHT_FRACTION = 0.75f
