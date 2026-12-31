package io.github.guscoria.metanoiaatril.ui.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.data.reading.Pace
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.ui.library.Cover
import io.github.guscoria.metanoiaatril.ui.settings.SubscreenTopBar
import io.github.guscoria.metanoiaatril.ui.settings.count

/** El ritmo de lectura: cada mes y, en [period], cada libro. Sin decir si es rápido o lento (docs/15, ES-16). */
@Composable
fun PaceScreen(viewModel: StatsViewModel, period: StatsPeriod, onBack: () -> Unit) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val words by viewModel.bookWords.collectAsStateWithLifecycle()
    val readBooks by viewModel.readBooks.collectAsStateWithLifecycle()
    Scaffold(topBar = { SubscreenTopBar(R.string.pace_title, onBack) }) { padding ->
        val loaded = stats ?: return@Scaffold
        val byHash = readBooks?.associateBy { it.contentHash } ?: return@Scaffold
        // En un mes, los seis que acaban en él; en un año, los doce.
        val months = if (period.byYear) List(12) { period.start.plusMonths(it.toLong()) } else List(6) { period.start.minusMonths(5L - it) }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    WordsPerMonth(months.map { StatsPeriod(it, byYear = false) }.map { it to loaded.pace(it, words) })
                    if (!words.complete) Note(R.string.pace_counting)
                    Text(
                        stringResource(R.string.pace_per_book, period.title.replaceFirstChar { it.lowercase(SPANISH) }),
                        Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            items(loaded.booksReadIn(period).mapNotNull(byHash::get), key = { it.contentHash }) { book ->
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                BookPace(book, loaded.pace(period, words, book.contentHash))
            }
            item { Note(R.string.pace_note, Modifier.padding(horizontal = 16.dp)) }
        }
    }
}

@Composable
private fun WordsPerMonth(months: List<Pair<StatsPeriod, Pace>>) {
    val spoken = months.mapNotNull { (month, pace) -> pace.wordsPerMinute?.let { "${month.monthName}: $it" } }
    ChartTitle(R.string.pace_per_month, null)
    BarChart(
        months.map { (month, pace) ->
            ChartBar((pace.wordsPerMinute ?: 0).toFloat(), 0f, if (months.size > 6) month.shortMonth.take(1) else month.shortMonth, pace.wordsPerMinute?.toString())
        },
        gap = 5.dp,
        description = spoken.joinToString(". ").ifEmpty { stringResource(R.string.pace_none) },
    )
}

@Composable
private fun BookPace(book: BookEntity, pace: Pace) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Su descripción repite el título.
        Cover(book, Modifier.size(width = 44.dp, height = 66.dp).clearAndSetSemantics {})
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val lines = listOfNotNull(
                pace.msPerPage?.let { Told(AnnotatedString(stringResource(R.string.pace_page, it.asPace)), stringResource(R.string.pace_page_spoken, it.asSpokenPace)) },
                // De un libro que ya no está solo se sabe esto si se contó antes de eliminarlo.
                pace.wordsPerMinute?.let { stringResource(R.string.pace_words, count(it)) }?.let { Told(AnnotatedString(it), it) },
            )
            lines.forEach { ToldText(it) }
        }
    }
}

@Composable
private fun Note(text: Int, modifier: Modifier = Modifier) {
    Text(stringResource(text), modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
