package io.github.guscoria.metanoiaatril.ui.stats

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.reading.GOAL_AMOUNTS
import io.github.guscoria.metanoiaatril.data.reading.GoalKind
import io.github.guscoria.metanoiaatril.data.reading.GoalProgress
import io.github.guscoria.metanoiaatril.data.reading.ReadingStats
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.reader.Choice
import io.github.guscoria.metanoiaatril.ui.reader.Label
import io.github.guscoria.metanoiaatril.ui.settings.SubscreenTopBar
import java.time.LocalDate
import java.time.format.TextStyle as NameStyle

/** Las metas y cuánto va de cada una (docs/15, ES-6 a ES-8). Sin ninguna, se abre ya con la hoja para poner la primera. */
@Composable
fun GoalsScreen(viewModel: StatsViewModel, onBack: () -> Unit) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val sumListening by viewModel.sumListening.collectAsStateWithLifecycle()
    val removed by viewModel.removedGoal.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var changing by rememberSaveable { mutableStateOf<GoalKind?>(null) }
    // Solo al entrar: al quitar la última no se vuelve a abrir.
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(goals) {
        if (entered) return@LaunchedEffect
        adding = goals?.isEmpty() ?: return@LaunchedEffect
        entered = true
    }
    val snackbar = remember { SnackbarHostState() }
    val message = stringResource(R.string.goals_removed)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(removed) {
        if (removed == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long)
        viewModel.onGoalNoticeClosed(undo = result == SnackbarResult.ActionPerformed)
    }
    Scaffold(
        topBar = { SubscreenTopBar(R.string.goals_title, onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.goals_new_short)) },
                // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.goals_new)) },
                onClick = { adding = true },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        val loaded = stats ?: return@Scaffold
        val amounts = goals ?: return@Scaffold
        val sum = sumListening ?: return@Scaffold
        if (amounts.isEmpty()) {
            BirdMessage(R.drawable.ave_colibri, 190.dp, stringResource(R.string.goals_empty_title), stringResource(R.string.goals_empty_body), Modifier.padding(padding))
        } else {
            Box(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                // Abajo, para que el botón flotante no tape nada.
                GoalList(loaded, amounts, sum, onChange = { changing = it }, Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(bottom = 88.dp))
            }
        }
        val close = {
            adding = false
            changing = null
        }
        if (adding || changing != null) {
            GoalSheet(
                changing,
                amounts,
                sum,
                onSave = { kind, amount ->
                    viewModel.setGoal(kind, amount)
                    close()
                },
                onRemove = {
                    viewModel.removeGoal(it)
                    close()
                },
                onDismiss = close,
            )
        }
    }
}

@Composable
private fun GoalList(stats: ReadingStats, goals: Map<GoalKind, Int>, sumListening: Boolean, onChange: (GoalKind) -> Unit, modifier: Modifier) {
    val today = LocalDate.now()
    Column(modifier) {
        goals.forEach { (kind, target) ->
            GoalRow(stats.progress(kind, target, today, sumListening), today, onClick = { onChange(kind) })
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        }
        if (goals.keys.any { it.ofTime }) {
            Text(
                stringResource(if (sumListening) R.string.goals_with_listened else R.string.goals_only_read),
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GoalRow(goal: GoalProgress, today: LocalDate, onClick: () -> Unit) {
    val time = goal.kind.ofTime
    val period = if (goal.kind.byYear) today.year.toString() else today.month.getDisplayName(NameStyle.FULL_STANDALONE, SPANISH)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.goals_change), role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Con letra grande, lo que va de la meta baja a otra línea en vez de partir el título.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (time) R.string.goals_time_in else R.string.goals_books_in, period), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    R.string.goals_done_of,
                    if (time) goal.done.asTime else goal.done.toString(),
                    if (time) stringResource(R.string.goals_hours, goal.target) else goal.target.toString(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { goal.fraction },
            // Con TalkBack sobra: las cifras ya lo dicen.
            modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        if (goal.met) Text(stringResource(R.string.goals_met), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** Poner una meta o, con [changing], cambiarla o quitarla. Al elegir una que ya existe sale con su número. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalSheet(
    changing: GoalKind?,
    goals: Map<GoalKind, Int>,
    sumListening: Boolean,
    onSave: (GoalKind, Int) -> Unit,
    onRemove: (GoalKind) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(changing ?: GoalKind.entries.firstOrNull { it !in goals } ?: GoalKind.BOOKS_MONTH) }
    var typed by rememberSaveable(kind) { mutableStateOf((goals[kind] ?: kind.suggested).toString()) }
    val amount = typed.toIntOrNull()?.takeIf { it in GOAL_AMOUNTS }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Todo se desplaza, también los botones: en horizontal, con el teclado abierto, tapaban el número que se escribe.
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(changing?.title ?: R.string.goals_new), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            if (changing == null) {
                Label(R.string.goals_what)
                Choice(listOf(false, true), kind.ofTime, { if (it) R.string.goals_time else R.string.stats_finished_books }, oneLine = true) { kind = GoalKind.of(it, kind.byYear) }
                Label(R.string.goals_every)
                Choice(listOf(false, true), kind.byYear, { if (it) R.string.stats_year else R.string.stats_month }, oneLine = true) { kind = GoalKind.of(kind.ofTime, it) }
            }
            Amount(kind, typed, amount, onType = { typed = it })
            val wrong = amount == null && typed.isNotEmpty()
            Text(
                when {
                    wrong -> amountRange()
                    !kind.ofTime -> stringResource(R.string.goals_books_note)
                    else -> stringResource(if (sumListening) R.string.goals_time_note_listened else R.string.goals_time_note)
                },
                // TalkBack recibe el aviso como error del campo; sin quitarlo de aquí, lo leería dos veces.
                Modifier.fillMaxWidth().then(if (wrong) Modifier.clearAndSetSemantics {} else Modifier),
                color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { amount?.let { onSave(kind, it) } }, Modifier.fillMaxWidth(), enabled = amount != null) { Text(stringResource(R.string.goals_save)) }
            if (changing != null) {
                TextButton(onClick = { onRemove(changing) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.goals_remove)) }
            }
        }
    }
}

/** El número, con − y + a los lados; al tocarlo se escribe (ES-7). [amount]: null si lo escrito no vale. */
@Composable
private fun Amount(kind: GoalKind, typed: String, amount: Int?, onType: (String) -> Unit) {
    var writing by rememberSaveable(kind) { mutableStateOf(false) }
    val style = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
    val step = { by: Int ->
        writing = false
        onType(((amount ?: 0) + by).coerceIn(GOAL_AMOUNTS).toString())
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(R.drawable.ic_remove, R.string.goals_less, enabled = amount != null && amount > GOAL_AMOUNTS.first) { step(-1) }
        if (writing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AmountField(kind, typed, wrong = amount == null && typed.isNotEmpty(), style, onType, onDone = { if (amount != null) writing = false })
                if (kind.ofTime) Text(" h", Modifier.clearAndSetSemantics {}, style = style)
            }
        } else {
            Text(
                if (kind.ofTime) stringResource(R.string.goals_hours, amount ?: 0) else (amount ?: 0).toString(),
                Modifier
                    .clickable(onClickLabel = stringResource(R.string.goals_write), role = Role.Button) { writing = true }
                    .widthIn(min = 72.dp)
                    .padding(8.dp)
                    // TalkBack dice el número nuevo al tocar − o +.
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = style,
            )
        }
        StepButton(R.drawable.ic_add, R.string.goals_more, enabled = amount == null || amount < GOAL_AMOUNTS.last) { step(1) }
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    OutlinedIconButton(onClick, enabled = enabled) { Icon(painterResource(icon), contentDescription = stringResource(label)) }
}

@Composable
private fun AmountField(
    kind: GoalKind,
    typed: String,
    wrong: Boolean,
    style: TextStyle,
    onType: (String) -> Unit,
    onDone: () -> Unit,
) {
    // Con el número anterior seleccionado: escribir lo sustituye.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(typed, TextRange(0, typed.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val label = stringResource(if (kind.ofTime) R.string.goals_hours_label else R.string.goals_books_label)
    val hint = amountRange()
    Column(Modifier.width(IntrinsicSize.Min), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicTextField(
            value = field,
            onValueChange = {
                if (it.text.length <= GOAL_AMOUNTS.last.toString().length && it.text.all(Char::isDigit)) {
                    field = it
                    onType(it.text)
                }
            },
            textStyle = style,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.width(72.dp).padding(vertical = 8.dp).focusRequester(focus).semantics {
                contentDescription = label
                if (wrong) error(hint)
            },
        )
        HorizontalDivider(thickness = 2.dp, color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun amountRange() = stringResource(R.string.goals_range, GOAL_AMOUNTS.first, GOAL_AMOUNTS.last)

private val GoalKind.title: Int
    @StringRes get() = when (this) {
        GoalKind.BOOKS_MONTH -> R.string.goals_books_month
        GoalKind.BOOKS_YEAR -> R.string.goals_books_year
        GoalKind.TIME_MONTH -> R.string.goals_time_month
        GoalKind.TIME_YEAR -> R.string.goals_time_year
    }

/** El número con el que empieza una meta nueva: los de la maqueta. */
private val GoalKind.suggested: Int
    get() = when (this) {
        GoalKind.BOOKS_MONTH -> 2
        GoalKind.BOOKS_YEAR -> 12
        GoalKind.TIME_MONTH -> 10
        GoalKind.TIME_YEAR -> 120
    }
