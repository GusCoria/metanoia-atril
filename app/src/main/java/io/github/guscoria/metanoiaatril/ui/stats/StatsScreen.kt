package io.github.guscoria.metanoiaatril.ui.stats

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle as LetterStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.reading.BookWords
import io.github.guscoria.metanoiaatril.data.reading.PeriodStats
import io.github.guscoria.metanoiaatril.data.reading.ReadingStats
import io.github.guscoria.metanoiaatril.data.reading.ReadingTime
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.data.reading.shortTime
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.reader.Choice
import io.github.guscoria.metanoiaatril.ui.settings.SubscreenTopBar
import io.github.guscoria.metanoiaatril.ui.settings.count
import io.github.guscoria.metanoiaatril.ui.spokenPace
import io.github.guscoria.metanoiaatril.ui.spokenTime
import io.github.guscoria.metanoiaatril.ui.theme.fitting
import io.github.guscoria.metanoiaatril.ui.theme.textScale
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val BAR_HEIGHT = 96.dp
private const val FAINT = 0.4f

/** Lo que no se sabe y lo que aún se está contando. */
private const val NOTHING = "—"
private const val COUNTING = "…"

// En español, como los textos de la app, aunque el teléfono esté en otro idioma.
internal val SPANISH = Locale.forLanguageTag("es")
private val MONTH_AND_YEAR = DateTimeFormatter.ofPattern("LLLL 'de' yyyy", SPANISH)

/** «Diciembre de 2026» o «2026». */
internal val StatsPeriod.title: String
    get() = if (byYear) start.year.toString() else MONTH_AND_YEAR.format(start).replaceFirstChar { it.titlecase(SPANISH) }

/** «Diciembre» y «Dic»: Android abrevia septiembre con cuatro letras. */
internal val StatsPeriod.monthName: String get() = start.month.getDisplayName(TextStyle.FULL_STANDALONE, SPANISH).replaceFirstChar { it.titlecase(SPANISH) }
internal val StatsPeriod.shortMonth: String get() = monthName.take(3)

/** Estadísticas: el mes o el año en cifras (docs/15, ES-1 a ES-4). [opened]: el que se ve al entrar; null, este mes. */
@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    opened: StatsPeriod?,
    onBack: () -> Unit,
    onOpenFinished: (StatsPeriod) -> Unit,
    onOpenPace: (StatsPeriod) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenPastGoals: () -> Unit,
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val sumListening by viewModel.sumListening.collectAsStateWithLifecycle()
    val words by viewModel.bookWords.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<GoalEdit?>(null) }
    Scaffold(topBar = { SubscreenTopBar(R.string.stats_title, onBack) }, snackbarHost = { GoalNotice(viewModel) }) { padding ->
        val loaded = stats ?: return@Scaffold
        val set = goals ?: return@Scaffold
        val sum = sumListening ?: return@Scaffold
        val today = LocalDate.now()
        if (loaded.firstDay == null && set.isEmpty) {
            BirdMessage(R.drawable.ave_colibri, 190.dp, stringResource(R.string.stats_empty_title), stringResource(R.string.stats_empty_body), Modifier.padding(padding)) {
                Button(onClick = { editing = set.newIn(StatsPeriod.of(today, byYear = false)) }) { Text(stringResource(R.string.goals_set)) }
            }
        } else {
            // También se llega a un mes con meta en el que no se leyó.
            val first = listOfNotNull(loaded.firstDay, set.months.firstOrNull()?.start, today).min()
            Box(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(bottom = 24.dp)) {
                    Summary(loaded, words, first, opened, onOpenFinished, onOpenPace) { period, shown ->
                        GoalsSection(set, period, shown, sum, onEdit = { editing = it }, onOpenGoals, onOpenPastGoals)
                    }
                }
            }
        }
        editing?.let { GoalSheet(it, set, sum, viewModel::setGoals, viewModel::removeGoal, onClose = { editing = null }) }
    }
}

/** [goals] va debajo, con el mes o el año a la vista. */
@Composable
private fun Summary(
    stats: ReadingStats,
    words: BookWords,
    first: LocalDate,
    opened: StatsPeriod?,
    onOpenFinished: (StatsPeriod) -> Unit,
    onOpenPace: (StatsPeriod) -> Unit,
    goals: @Composable (StatsPeriod, PeriodStats) -> Unit,
) {
    var byYear by rememberSaveable { mutableStateOf(opened?.byYear ?: false) }
    // null: el mes o el año en curso, aunque cambie con la pantalla abierta.
    var chosen by rememberSaveable { mutableStateOf(opened?.start) }
    val today = LocalDate.now()
    val period = StatsPeriod.of(chosen ?: today, byYear)
    // Al cambiar de año a mes, o en los extremos, nunca se sale de lo que hay.
    val show = { day: LocalDate -> chosen = maxOf(first, minOf(today, day)) }
    val shown = stats.of(period)
    val pace = stats.pace(period, words)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Choice(listOf(false, true), byYear, { if (it) R.string.stats_year else R.string.stats_month }) { byYear = it }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Arrow(
                if (byYear) R.string.stats_previous_year else R.string.stats_previous_month,
                back = true,
                enabled = period.start > StatsPeriod.of(first, byYear).start,
            ) { show(if (byYear) period.start.minusDays(1) else period.start.minusMonths(1)) }
            BoxWithConstraints(Modifier.weight(1f)) {
                Text(
                    period.title,
                    Modifier.fillMaxWidth().semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                    style = MaterialTheme.typography.titleLarge.fitting(period.title.split(' '), maxWidth),
                    textAlign = TextAlign.Center,
                )
            }
            Arrow(
                if (byYear) R.string.stats_next_year else R.string.stats_next_month,
                back = false,
                enabled = period.start < StatsPeriod.of(today, byYear).start,
            ) { show(period.end) }
        }
        val figures = listOf(
            Figure(shown.time.readMs.asTime, readLabel(shown.time.readMs), stringResource(R.string.stats_read_spoken, shown.time.readMs.asSpokenTime)),
            Figure(shown.time.listenedMs.asTime, listenedLabel(shown.time.listenedMs), stringResource(R.string.stats_listened_spoken, shown.time.listenedMs.asSpokenTime)),
            Figure(
                count(shown.finished),
                pluralStringResource(R.plurals.stats_finished, shown.finished),
                action = stringResource(R.string.stats_show_finished),
                onClick = if (shown.finished > 0) ({ onOpenFinished(period) }) else null,
            ),
            Figure(count(shown.pages), pluralStringResource(R.plurals.stats_pages, shown.pages)),
            Figure(
                pace.msPerPage?.asPace ?: NOTHING,
                stringResource(R.string.stats_page_time),
                pace.msPerPage?.let { stringResource(R.string.pace_page_spoken, it.asSpokenPace) }.orEmpty(),
                action = stringResource(R.string.pace_show),
                onClick = if (pace.msPerPage != null) ({ onOpenPace(period) }) else null,
            ),
            Figure(if (pace.counting) COUNTING else pace.wordsPerMinute?.let { count(it) } ?: NOTHING, stringResource(R.string.stats_words)),
        )
        // Con letra muy grande en una pantalla estrecha, de dos en dos se partían las palabras.
        val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
        val columns = if (width / textScale() < 240.dp) 1 else 2
        BoxWithConstraints {
            // Lo que deja un recuadro con flecha.
            val style = MaterialTheme.typography.headlineSmall.fitting(figures.map { it.value }, (maxWidth - 10.dp * (columns - 1)) / columns - 44.dp)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                figures.chunked(columns).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { FigureCard(it, style, Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (byYear) FinishedPerMonth(shown.months) else TimePerDay(shown.days)
    }
    goals(period, shown)
}

@Composable
internal fun Arrow(@StringRes label: Int, back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(label), modifier = Modifier.rotate(if (back) 180f else 0f))
    }
}

/** TalkBack dice [spoken] y, de lo que hace [onClick], [action]. */
private class Figure(val value: String, val label: String, val spoken: String = "$value $label", val action: String? = null, val onClick: (() -> Unit)? = null)

/** Una cifra en su recuadro. Si abre algo, lleva una flecha. */
@Composable
private fun FigureCard(figure: Figure, style: LetterStyle, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val onClick = figure.onClick
    val click = if (onClick != null) {
        Modifier.clickable(onClickLabel = figure.action, role = Role.Button, onClick = onClick)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Column(
        modifier
            .fillMaxHeight()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .then(click)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row {
            // TalkBack no dice nada de una raya ni de unos puntos.
            val spoken = when (figure.value) {
                NOTHING -> "${figure.label}: ${stringResource(R.string.pace_none)}"
                COUNTING -> stringResource(R.string.pace_counting)
                else -> figure.spoken
            }
            Text(figure.value, Modifier.weight(1f).semantics { contentDescription = spoken }, style = style, maxLines = 1)
            if (onClick != null) Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Text(figure.label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Cuánto se leyó cada día; en claro, lo escuchado (ES-2). */
@Composable
private fun TimePerDay(days: List<ReadingTime>) {
    // Unos segundos sueltos no llegan a un minuto: no se dicen.
    val spoken = days.withIndex().filter { it.value.readMs.asMinutes + it.value.listenedMs.asMinutes > 0 }.map { (index, day) ->
        val parts = listOfNotNull(
            day.readMs.takeIf { it.asMinutes > 0 }?.let { stringResource(R.string.stats_read_spoken, it.asSpokenTime) },
            day.listenedMs.takeIf { it.asMinutes > 0 }?.let { stringResource(R.string.stats_listened_spoken, it.asSpokenTime) },
        )
        stringResource(R.string.stats_day, index + 1, parts.joinToString())
    }
    val longest = days.maxOf { it.total }
    ChartTitle(
        R.string.stats_per_day,
        if (longest > 0) Told(AnnotatedString(stringResource(R.string.stats_longest_day, longest.asTime)), stringResource(R.string.stats_longest_day, longest.asSpokenTime)) else null,
    )
    BarChart(
        days.mapIndexed { index, day ->
            val number = index + 1
            // Uno por semana y el último.
            ChartBar(day.readMs.toFloat(), day.listenedMs.toFloat(), number.toString().takeIf { index % 7 == 0 && days.size - number > 2 || number == days.size })
        },
        gap = 2.dp,
        description = spoken.joinToString(". ").ifEmpty { stringResource(R.string.stats_no_time) },
    )
    // Con TalkBack sobra: la gráfica ya dice qué es cada tiempo.
    FlowRow(Modifier.padding(top = 6.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Legend(R.string.stats_read, 1f)
        Legend(R.string.stats_listened, FAINT)
    }
}

@Composable
private fun FinishedPerMonth(months: List<Int>) {
    val spoken = months.withIndex().filter { it.value > 0 }.map { (index, finished) ->
        "${Month.of(index + 1).getDisplayName(TextStyle.FULL_STANDALONE, SPANISH)}: $finished"
    }
    ChartTitle(R.string.stats_per_month, null)
    BarChart(
        months.mapIndexed { index, finished ->
            ChartBar(finished.toFloat(), 0f, Month.of(index + 1).getDisplayName(TextStyle.NARROW_STANDALONE, SPANISH), finished.takeIf { it > 0 }?.toString())
        },
        gap = 5.dp,
        description = spoken.joinToString(". ").ifEmpty { stringResource(R.string.stats_no_finished) },
    )
}

@Composable
internal fun ChartTitle(@StringRes title: Int, detail: Told?) {
    // Con letra grande, el detalle baja a otra línea en vez de partir el título.
    FlowRow(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        SectionTitle(title, Modifier.padding(end = 8.dp))
        if (detail != null) ToldText(detail, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun SectionTitle(@StringRes title: Int, modifier: Modifier) {
    Text(stringResource(title), modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** [solid] y, encima y en claro, [faint]. [label] va debajo de la línea y [value], sobre la barra. */
internal class ChartBar(val solid: Float, val faint: Float, val label: String?, val value: String? = null)

/** Barras hasta la más alta. TalkBack oye [description] en lugar de cada una. */
@Composable
internal fun BarChart(bars: List<ChartBar>, gap: Dp, description: String) {
    val highest = bars.maxOf { it.solid + it.faint }
    val color = MaterialTheme.colorScheme.primary
    val small = MaterialTheme.typography.labelSmall
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        // Con letra grande encogen para no tocarse. En un mes solo llevan número algunos días, y les sobra sitio.
        val words = bars.mapNotNull { it.value } + bars.mapNotNull { it.label }.takeIf { it.size == bars.size }.orEmpty()
        val style = if (words.isEmpty()) small else small.fitting(words, (maxWidth - gap * (bars.size - 1)) / bars.size - 2.dp)
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = BAR_HEIGHT), Arrangement.spacedBy(gap), Alignment.Bottom) {
                bars.forEach { bar ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (bar.value != null) Text(bar.value, style = style, maxLines = 1)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))) {
                            BarPart(bar.faint / highest, color.copy(alpha = FAINT))
                            BarPart(bar.solid / highest, color)
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), Arrangement.spacedBy(gap)) {
                bars.forEach { bar ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        // Más ancha que su barra en un mes: sobresale hacia los días sin número.
                        if (bar.label != null) {
                            Text(bar.label, Modifier.wrapContentWidth(unbounded = true), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

/** [fraction] no es un número si no hay ninguna barra. */
@Composable
private fun BarPart(fraction: Float, color: Color) {
    if (fraction > 0) Spacer(Modifier.fillMaxWidth().height((BAR_HEIGHT * fraction).coerceAtLeast(2.dp)).background(color))
}

@Composable
private fun Legend(@StringRes label: Int, alpha: Float) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = alpha)))
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val ReadingTime.total: Long get() = readMs + listenedMs

private val Long.asMinutes: Int get() = (this / 60_000L).toInt()

/** «25 min», «1 h 05», como en el cronómetro del lector. */
internal val Long.asTime: String get() = shortTime(asMinutes)

internal val Long.asSpokenTime: String get() = spokenTime(asMinutes)

/** «1:37»: minutos y segundos. */
internal val Long.asPace: String get() = "%d:%02d".format(this / 60_000, this / 1000 % 60)

internal val Long.asSpokenPace: String get() = spokenPace((this / 1000).toInt())

/** Lo que se ve y lo que dice TalkBack. */
internal class Told(val text: AnnotatedString, val spoken: String)

@Composable
internal fun ToldText(told: Told, style: LetterStyle = MaterialTheme.typography.bodyMedium) {
    Text(told.text, Modifier.semantics { contentDescription = told.spoken }, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** «7 h leídas», «25 min leídos». */
@Composable
private fun readLabel(ms: Long) = stringResource(if (ms.asMinutes >= 60) R.string.stats_read_hours else R.string.stats_read_minutes)

@Composable
private fun listenedLabel(ms: Long) = stringResource(if (ms.asMinutes >= 60) R.string.stats_listened_hours else R.string.stats_listened_minutes)
