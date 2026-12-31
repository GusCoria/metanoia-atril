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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.FinishedBook
import io.github.guscoria.metanoiaatril.data.reading.StatsPeriod
import io.github.guscoria.metanoiaatril.ui.AtrilSnackbarHost
import io.github.guscoria.metanoiaatril.ui.library.Cover
import io.github.guscoria.metanoiaatril.ui.notes.noteDate
import io.github.guscoria.metanoiaatril.ui.settings.SubscreenTopBar

/** Qué libros se terminaron en [period], para quitar de la cuenta los que no tocan (docs/15, ES-5). */
@Composable
fun FinishedBooksScreen(viewModel: StatsViewModel, period: StatsPeriod, onBack: () -> Unit) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val uncounted by viewModel.uncounted.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val message = uncounted?.let { stringResource(R.string.stats_uncounted, it.book.title) }
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(uncounted) {
        if (message == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long)
        viewModel.onUncountedNoticeClosed(undo = result == SnackbarResult.ActionPerformed)
    }
    Scaffold(
        topBar = { SubscreenTopBar(R.string.stats_finished_books, onBack) },
        snackbarHost = { AtrilSnackbarHost(snackbar) },
    ) { padding ->
        val readings = stats?.finishedIn(period) ?: return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(
                    "${period.title} · ${pluralStringResource(R.plurals.stats_books, readings.size, readings.size)}",
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(readings, key = { "${it.book.contentHash} ${it.readAt}" }) { reading ->
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                FinishedRow(reading, onUncount = { viewModel.uncount(reading) })
            }
        }
    }
}

@Composable
private fun FinishedRow(reading: FinishedBook, onUncount: () -> Unit) {
    val book = reading.book
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        // Su descripción repite el título.
        Cover(book, Modifier.size(width = 44.dp, height = 66.dp).clearAndSetSemantics {})
        Column(Modifier.weight(1f).padding(horizontal = 16.dp).semantics(mergeDescendants = true) {}) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                book.authors ?: stringResource(R.string.library_no_author),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (reading.number > 1) "${noteDate(reading.readAt)} · ${stringResource(R.string.stats_reread, reading.number)}" else noteDate(reading.readAt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onUncount) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.stats_uncount, book.title))
        }
    }
}
