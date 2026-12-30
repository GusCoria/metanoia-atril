package io.github.guscoria.metanoiaatril.ui.stats

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.ui.settings.SubscreenTopBar
import java.time.LocalDate

/** Las metas de los meses y los años terminados. Solo se miran: tocar una abre las estadísticas de entonces (docs/15, ES-18). */
@Composable
fun PastGoalsScreen(viewModel: StatsViewModel, onBack: () -> Unit, onOpen: (StatsPeriod) -> Unit) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val sumListening by viewModel.sumListening.collectAsStateWithLifecycle()
    Scaffold(topBar = { SubscreenTopBar(R.string.goals_past, onBack) }) { padding ->
        val loaded = stats ?: return@Scaffold
        val set = goals ?: return@Scaffold
        val sum = sumListening ?: return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            set.past(LocalDate.now()).groupBy { it.start.year }.forEach { (year, periods) ->
                item(key = year) {
                    Text(
                        year.toString(),
                        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                items(periods, key = { "${it.start} ${it.byYear}" }) { period ->
                    val shown = loaded.of(period)
                    val told = set.of(period).map { goal ->
                        val target = set[goal] ?: 0
                        shown.progress(goal.ofTime, target, sum).told(goalAmount(goal.ofTime, target))
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    LinkRow(if (period.byYear) stringResource(R.string.goals_whole_year) else period.monthName, onClick = { onOpen(period) }, *told.toTypedArray())
                }
            }
        }
    }
}
