package io.github.guscoria.metanoiaatril.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.reading.Goal
import io.github.guscoria.metanoiaatril.data.reading.GoalProgress
import io.github.guscoria.metanoiaatril.data.reading.Goals
import io.github.guscoria.metanoiaatril.data.reading.PeriodStats
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.Bird
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.settings.SubscreenTopBar
import io.github.guscoria.metanoiaatril.ui.spokenTime
import java.time.LocalDate

/** Las metas de los meses que vienen (docs/15, ES-15). Las del mes y el año en curso están en Estadísticas. */
@Composable
fun GoalsScreen(viewModel: StatsViewModel, onBack: () -> Unit) {
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val sumListening by viewModel.sumListening.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<GoalEdit?>(null) }
    val now = StatsPeriod.of(LocalDate.now(), byYear = false)
    Scaffold(
        topBar = { SubscreenTopBar(R.string.goals_next, onBack) },
        snackbarHost = { GoalNotice(viewModel) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(stringResource(R.string.goals_new_short)) },
                // Material oculta el texto a los lectores de pantalla: el nombre va en el icono.
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.goals_new)) },
                // Empieza por el mes siguiente: el de ahora no sale en esta lista.
                onClick = { editing = goals?.newIn(StatsPeriod(now.end, byYear = false)) },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        val set = goals ?: return@Scaffold
        val sum = sumListening ?: return@Scaffold
        val months = set.months.filter { it.start > now.start }
        if (months.isEmpty()) {
            BirdMessage(R.drawable.ave_colibri, 190.dp, stringResource(R.string.goals_none_next), stringResource(R.string.goals_none_body), Modifier.padding(padding))
        } else {
            Box(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                // Abajo, para que el botón flotante no tape nada.
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(bottom = 88.dp)) {
                    months.forEach { month ->
                        val own = set.of(month)
                        val amounts = own.map { goalAmount(it.ofTime, set[it] ?: 0) }
                        val spoken = own.map { goalAmount(it.ofTime, set[it] ?: 0, spoken = true) }
                        LinkRow(month.title, onClick = { editing = GoalEdit(own.first(), new = false) }, Told(AnnotatedString(amounts.joinToString(" · ")), spoken.joinToString()))
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
        editing?.let { GoalSheet(it, set, sum, viewModel::setGoals, viewModel::removeGoal, onClose = { editing = null }) }
    }
}

/** Las metas de [period], debajo de su gráfica. Las de un periodo pasado solo se miran (ES-15). */
@Composable
internal fun GoalsSection(
    goals: Goals,
    period: StatsPeriod,
    stats: PeriodStats,
    sumListening: Boolean,
    onEdit: (GoalEdit) -> Unit,
    onOpenNext: () -> Unit,
    onOpenPast: () -> Unit,
) {
    val today = LocalDate.now()
    val current = today in period
    val own = goals.of(period)
    if (own.isEmpty() && !current) return
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(R.string.goals_title, Modifier.weight(1f).padding(vertical = 8.dp))
        if (current && own.isNotEmpty()) {
            val spoken = stringResource(R.string.goals_new)
            TextButton(onClick = { onEdit(goals.newIn(period)) }, Modifier.semantics { contentDescription = spoken }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.padding(end = 4.dp).size(18.dp))
                Text(stringResource(R.string.goals_new_short), Modifier.clearAndSetSemantics {})
            }
        }
    }
    if (own.isEmpty()) {
        // Aquí no vale BirdMessage: ya se desplaza toda la pantalla.
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Bird(R.drawable.ave_colibri, 130.dp)
            Text(stringResource(if (period.byYear) R.string.goals_none_year else R.string.goals_none_month), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.goals_none_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { onEdit(goals.newIn(period)) }) { Text(stringResource(R.string.goals_set)) }
        }
    }
    own.forEach { goal ->
        GoalRow(stats.progress(goal.ofTime, goals[goal] ?: 0, sumListening), onClick = if (current) ({ onEdit(GoalEdit(goal, new = false)) }) else null)
    }
    if (own.any { it.ofTime }) {
        Text(
            stringResource(if (sumListening) R.string.goals_with_listened else R.string.goals_only_read),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (current && goals.months.any { it.start > today }) {
        HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
        LinkRow(stringResource(R.string.goals_next), onOpenNext)
    }
    if (current && goals.past(today).isNotEmpty()) {
        HorizontalDivider(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
        LinkRow(stringResource(R.string.goals_past), onOpenPast)
    }
}

/** [onClick]: null en un periodo pasado. */
@Composable
private fun GoalRow(goal: GoalProgress, onClick: (() -> Unit)?) {
    val click = if (onClick != null) {
        Modifier.clickable(onClickLabel = stringResource(R.string.goals_change), role = Role.Button, onClick = onClick)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Column(Modifier.fillMaxWidth().then(click).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Con letra grande, lo que va de la meta baja a otra línea en vez de partir el título.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (goal.ofTime) R.string.goals_time_label else R.string.goals_books_label), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleMedium)
            ToldText(goal.told(nameBooks = false))
        }
        LinearProgressIndicator(
            progress = { goal.fraction },
            // Con TalkBack sobra: las cifras ya lo dicen.
            modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
internal fun LinkRow(title: String, onClick: () -> Unit, vararg details: Told) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            details.forEach { ToldText(it) }
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** «3 de 2 · Cumplida» o, con [nameBooks], «3 de 2 libros · Cumplida». */
@Composable
internal fun GoalProgress.told(nameBooks: Boolean): Told {
    val target = if (ofTime || nameBooks) goalAmount(ofTime, target) else target.toString()
    val spokenTarget = if (ofTime) goalAmount(ofTime = true, this.target, spoken = true) else target
    val progress = stringResource(R.string.goals_done_of, if (ofTime) done.asTime else done.toString(), target)
    val spoken = stringResource(R.string.goals_done_of, if (ofTime) done.asSpokenTime else done.toString(), spokenTarget)
    val reached = stringResource(R.string.goals_met)
    val color = MaterialTheme.colorScheme.primary
    val text = buildAnnotatedString {
        append(progress)
        if (met) {
            append(" · ")
            withStyle(SpanStyle(color = color)) { append(reached) }
        }
    }
    return Told(text, if (met) "$spoken. $reached" else spoken)
}

/** «2 libros», «10 h» o, para TalkBack, «10 horas». */
@Composable
internal fun goalAmount(ofTime: Boolean, amount: Int, spoken: Boolean = false) = when {
    !ofTime -> pluralStringResource(R.plurals.stats_books, amount, amount)
    spoken -> spokenTime(amount * 60)
    else -> stringResource(R.string.goals_hours, amount)
}

/** «Meta quitada · Deshacer» (ES-8). */
@Composable
internal fun GoalNotice(viewModel: StatsViewModel) {
    val removed by viewModel.removedGoal.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val message = stringResource(R.string.goals_removed)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(removed) {
        if (removed == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long)
        viewModel.onGoalNoticeClosed(undo = result == SnackbarResult.ActionPerformed)
    }
    AtrilSnackbarHost(snackbar)
}
