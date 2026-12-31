package io.github.guscoria.metanoiaatril.ui.stats

import android.icu.text.ListFormatter
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.reading.GOAL_AMOUNTS
import io.github.guscoria.metanoiaatril.data.reading.Goal
import io.github.guscoria.metanoiaatril.data.reading.Goals
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.ui.reader.Choice
import io.github.guscoria.metanoiaatril.ui.reader.Label
import io.github.guscoria.metanoiaatril.ui.textFlush
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import java.io.Serializable
import java.time.LocalDate

private const val DISABLED = 0.38f

/** La hoja abierta: cambia [goal] o, si es una [new], empieza por ella y deja elegir los meses. */
internal data class GoalEdit(val goal: Goal, val new: Boolean) : Serializable

/** Una meta nueva para [period]: de tiempo si ya tiene la de libros y le falta esa. */
internal fun Goals.newIn(period: StatsPeriod) = GoalEdit(Goal(ofTime = of(period) == listOf(Goal(false, period)), period), new = true)

/** Poner una meta en uno o varios meses, o en el año; cambiarla o quitarla. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalSheet(
    edit: GoalEdit,
    goals: Goals,
    sumListening: Boolean,
    onSave: (List<Goal>, Int) -> Unit,
    onRemove: (Goal) -> Unit,
    onClose: () -> Unit,
) {
    val today = LocalDate.now()
    var ofTime by rememberSaveable { mutableStateOf(edit.goal.ofTime) }
    var byYear by rememberSaveable { mutableStateOf(edit.goal.period.byYear) }
    var year by rememberSaveable { mutableIntStateOf(edit.goal.period.start.year) }
    var periods by rememberSaveable { mutableStateOf(listOf(edit.goal.period)) }
    val number = { (periods.singleOrNull()?.let { goals[Goal(ofTime, it)] } ?: suggested(ofTime, byYear)).toString() }
    var typed by rememberSaveable { mutableStateOf(number()) }
    var changed by rememberSaveable { mutableStateOf(false) }
    var writing by rememberSaveable { mutableStateOf(false) }
    val startOver = {
        typed = number()
        changed = false
        writing = false
    }
    val choose = { chosen: List<StatsPeriod> ->
        periods = chosen
        // Un mes solo sale con su número. Al marcar más, o si ya se cambió, se queda el que hay.
        if (chosen.size == 1 && !changed) startOver()
    }
    val chosen = periods.map { Goal(ofTime, it) }
    val amount = typed.toIntOrNull()?.takeIf { it in GOAL_AMOUNTS }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Todo se desplaza, también los botones: en horizontal, con el teclado abierto, tapaban el número que se escribe.
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (edit.new) stringResource(R.string.goals_new) else stringResource(R.string.goals_of, edit.goal.period.title.replaceFirstChar { it.lowercase(SPANISH) }),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            Label(R.string.goals_what)
            Choice(listOf(false, true), ofTime, { if (it) R.string.goals_time else R.string.stats_finished_books }) {
                ofTime = it
                startOver()
            }
            if (edit.new) {
                Label(R.string.goals_for)
                Choice(listOf(false, true), byYear, { if (it) R.string.stats_year else R.string.goals_months }) {
                    byYear = it
                    year = today.year
                    periods = listOf(StatsPeriod.of(today, it))
                    startOver()
                }
                if (!byYear) {
                    MonthPicker(
                        year,
                        periods,
                        today,
                        hasGoal = { goals[Goal(ofTime, it)] != null },
                        // Sin marcas de otro año: guardarían meses que ya no se ven.
                        onYear = {
                            year = it
                            choose(emptyList())
                        },
                        onChoose = choose,
                    )
                }
            }
            // Con el teclado abierto se ve el número entero y, debajo, si no vale.
            val shown = remember { BringIntoViewRequester() }
            val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
            LaunchedEffect(writing, keyboard) { if (writing) shown.bringIntoView() }
            Column(Modifier.bringIntoViewRequester(shown), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Amount(ofTime, typed, amount, writing, onWriting = { writing = it }) {
                    typed = it
                    changed = true
                }
                val wrong = amount == null && typed.isNotEmpty()
                Text(
                    when {
                        wrong -> amountRange()
                        edit.new && !byYear -> monthsMessage(chosen, goals, today)
                        edit.new && goals[chosen.single()] != null -> stringResource(R.string.goals_year_replaces)
                        edit.new -> stringResource(R.string.goals_year_repeats)
                        !ofTime -> stringResource(R.string.goals_books_note)
                        else -> stringResource(if (sumListening) R.string.goals_time_note_listened else R.string.goals_time_note)
                    },
                    // TalkBack recibe el aviso como error del campo; sin quitarlo de aquí, lo leería dos veces. Lo demás lo dice al
                    // cambiar: si no, «Todo el año» no decía si marcaba los meses o los quitaba.
                    Modifier.fillMaxWidth().then(if (wrong) Modifier.clearAndSetSemantics {} else Modifier.semantics { liveRegion = LiveRegionMode.Polite }),
                    color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            Button(
                onClick = {
                    onSave(chosen, amount ?: return@Button)
                    onClose()
                },
                Modifier.fillMaxWidth(),
                enabled = amount != null && chosen.isNotEmpty(),
            ) {
                Text(if (chosen.size > 1) stringResource(R.string.goals_save_months, chosen.size) else stringResource(R.string.goals_save))
            }
            if (!edit.new && goals[chosen.single()] != null) {
                TextButton(
                    onClick = {
                        onRemove(chosen.single())
                        onClose()
                    },
                    Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.goals_remove)) }
            }
        }
    }
}

/** Dónde se pondrá y, sin callarlo, qué metas sustituye. */
@Composable
private fun monthsMessage(chosen: List<Goal>, goals: Goals, today: LocalDate): String {
    if (chosen.isEmpty()) return stringResource(R.string.goals_choose_month)
    val names = { list: List<Goal> -> ListFormatter.getInstance(SPANISH).format(list.map { it.period.monthName.lowercase(SPANISH) }) }
    val replaced = chosen.filter { goals[it] != null }
    val replaces = if (replaced.isEmpty()) null else pluralStringResource(R.plurals.goals_replaces, replaced.size, names(replaced).replaceFirstChar { it.titlecase(SPANISH) })
    if (replaces != null && chosen.size == 1) return replaces
    val year = chosen.first().period.start.year
    val where = names(chosen).let { if (year == today.year) it else stringResource(R.string.goals_months_of, it, year) }
    return listOfNotNull(stringResource(R.string.goals_sets, where), replaces).joinToString(" ")
}

/** Los meses de [year]: uno o varios a la vez, el de [today] y los siguientes (ES-12). Un punto señala los que ya tienen esta meta. */
@Composable
private fun MonthPicker(
    year: Int,
    chosen: List<StatsPeriod>,
    today: LocalDate,
    hasGoal: (StatsPeriod) -> Boolean,
    onYear: (Int) -> Unit,
    onChoose: (List<StatsPeriod>) -> Unit,
) {
    val months = List(12) { StatsPeriod(LocalDate.of(year, it + 1, 1), byYear = false) }
    val open = months.filter { it.start >= today.withDayOfMonth(1) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Arrow(R.string.stats_previous_year, back = true, enabled = year > today.year) { onYear(year - 1) }
        Text(
            year.toString(),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Arrow(R.string.stats_next_year, back = false, enabled = true) { onYear(year + 1) }
    }
    BoxWithConstraints {
        val style = MaterialTheme.typography.labelLarge.fitting(months.map { it.chipText(hasGoal(it)) }, (maxWidth - 18.dp) / 4 - 8.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            months.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { month ->
                        MonthChip(month, month in chosen, month in open, hasGoal(month), style, Modifier.weight(1f)) { on ->
                            onChoose(if (on) (chosen + month).sortedBy { it.start } else chosen - month)
                        }
                    }
                }
            }
        }
    }
    // Si al lado no cabe una palabra entera, el botón baja a otra línea.
    FlowRow(horizontalArrangement = Arrangement.End, itemVerticalAlignment = Alignment.CenterVertically) {
        // Con TalkBack sobra: cada mes ya lo dice.
        Text(
            if (months.any(hasGoal)) stringResource(R.string.goals_dot) else "",
            Modifier.weight(1f).clearAndSetSemantics {},
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { onChoose(if (chosen.size == open.size) emptyList() else open) }, Modifier.textFlush(end = true)) { Text(stringResource(R.string.goals_whole_year)) }
    }
}

private fun StatsPeriod.chipText(hasGoal: Boolean) = if (hasGoal) "$shortMonth •" else shortMonth

@Composable
private fun MonthChip(
    month: StatsPeriod,
    on: Boolean,
    enabled: Boolean,
    hasGoal: Boolean,
    style: TextStyle,
    modifier: Modifier,
    onChange: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val name = month.monthName
    val spoken = if (hasGoal) stringResource(R.string.goals_month_has, name) else name
    Box(
        modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else DISABLED)
            .clip(shape)
            .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .border(1.dp, if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, shape)
            .toggleable(on, enabled, Role.Checkbox, onValueChange = onChange)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            month.chipText(hasGoal),
            Modifier.clearAndSetSemantics { contentDescription = spoken },
            color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            style = style,
            maxLines = 1,
        )
    }
}

/** El número, con −10, −, + y +10 a los lados; al tocarlo se escribe (ES-7). [amount]: null si lo escrito no vale. */
@Composable
private fun Amount(ofTime: Boolean, typed: String, amount: Int?, writing: Boolean, onWriting: (Boolean) -> Unit, onType: (String) -> Unit) {
    val step = { by: Int ->
        onWriting(false)
        onType(((amount ?: 0) + by).coerceIn(GOAL_AMOUNTS).toString())
    }
    val less = amount != null && amount > GOAL_AMOUNTS.first
    val more = amount == null || amount < GOAL_AMOUNTS.last
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(R.string.goals_ten_less, less, { step(-10) }) { TenText("−10") }
        StepButton(R.string.goals_less, less, { step(-1) }) { Icon(painterResource(R.drawable.ic_remove), contentDescription = null) }
        BoxWithConstraints(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
            val normal = MaterialTheme.typography.headlineMedium
            // «999 h» mide menos de tres veces su letra: en una pantalla estrecha, o con letra grande, encoge.
            val size = with(LocalDensity.current) { minOf(normal.fontSize.toPx(), constraints.maxWidth / 3f).toSp() }
            val style = normal.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = size, lineHeight = TextUnit.Unspecified, textAlign = TextAlign.Center)
            if (writing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AmountField(ofTime, typed, wrong = amount == null && typed.isNotEmpty(), style, onType, onDone = { if (amount != null) onWriting(false) })
                    if (ofTime) Text(" h", Modifier.clearAndSetSemantics {}, style = style)
                }
            } else {
                val spoken = if (ofTime) goalAmount(ofTime = true, amount ?: 0, spoken = true) else (amount ?: 0).toString()
                Text(
                    if (ofTime) stringResource(R.string.goals_hours, amount ?: 0) else (amount ?: 0).toString(),
                    Modifier
                        .clickable(onClickLabel = stringResource(R.string.goals_write), role = Role.Button) { onWriting(true) }
                        .widthIn(min = 72.dp)
                        .padding(vertical = 8.dp)
                        // TalkBack dice el número nuevo al tocar los botones.
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = spoken
                        },
                    style = style,
                    maxLines = 1,
                )
            }
        }
        StepButton(R.string.goals_more, more, { step(1) }) { Icon(painterResource(R.drawable.ic_add), contentDescription = null) }
        StepButton(R.string.goals_ten_more, more, { step(10) }) { TenText("+10") }
    }
}

@Composable
private fun StepButton(@StringRes label: Int, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val spoken = stringResource(label)
    OutlinedIconButton(onClick, Modifier.semantics { contentDescription = spoken }, enabled = enabled, content = content)
}

@Composable
private fun TenText(text: String) {
    // Los dos del mismo tamaño, dentro de los 40 dp del botón.
    val style = MaterialTheme.typography.labelLarge.fitting(listOf("−10", "+10"), 32.dp)
    Text(text, Modifier.clearAndSetSemantics {}, style = style, maxLines = 1)
}

@Composable
private fun AmountField(
    ofTime: Boolean,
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
    val label = stringResource(if (ofTime) R.string.goals_hours_label else R.string.goals_books_label)
    val hint = amountRange()
    Column(Modifier.width(IntrinsicSize.Min), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicTextField(
            value = field,
            onValueChange = {
                if (it.text.length <= GOAL_AMOUNTS.last.toString().length && it.text.all(Char::isDigit)) {
                    // Mover el cursor no es escribir.
                    if (it.text != field.text) onType(it.text)
                    field = it
                }
            },
            textStyle = style,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .width(with(LocalDensity.current) { style.fontSize.toDp() * 2 })
                .padding(vertical = 8.dp)
                .focusRequester(focus)
                .semantics {
                    contentDescription = label
                    if (wrong) error(hint)
                },
        )
        HorizontalDivider(thickness = 2.dp, color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun amountRange() = stringResource(R.string.goals_range, GOAL_AMOUNTS.first, GOAL_AMOUNTS.last)

/** El número con el que empieza una meta nueva: los de la maqueta. */
private fun suggested(ofTime: Boolean, byYear: Boolean) = when {
    ofTime -> if (byYear) 120 else 10
    else -> if (byYear) 12 else 2
}
