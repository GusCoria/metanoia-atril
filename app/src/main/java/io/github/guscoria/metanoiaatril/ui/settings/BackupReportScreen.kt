package io.github.guscoria.metanoiaatril.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.backup.BackupLog
import io.github.guscoria.metanoiaatril.data.backup.LogEntry
import io.github.guscoria.metanoiaatril.data.backup.LogEvent
import io.github.guscoria.metanoiaatril.data.backup.LogReason
import io.github.guscoria.metanoiaatril.ui.reader.Detail
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class BackupReportViewModel @Inject constructor(log: BackupLog) : ViewModel() {
    /** null hasta leerlo. */
    val entries: StateFlow<List<LogEntry>?> = log.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)
}

private enum class ReportFilter(@param:StringRes val label: Int, val shows: (LogEntry) -> Boolean) {
    ALL(R.string.report_all, { true }),
    PROBLEMS(R.string.report_problems, { it.failed || it.reason != null }),
    CREATED(R.string.report_created, { it.event in setOf(LogEvent.CREATED, LogEvent.AUTOMATIC, LogEvent.AUTOMATIC_IN_FOLDER) }),
    RESTORED(R.string.report_restored, { it.event in setOf(LogEvent.OPENED, LogEvent.RESTORED, LogEvent.UNDONE) }),
    IMPORTED(R.string.report_imported, { it.event == LogEvent.IMPORTED }),
    SHARED(R.string.report_shared, { it.event == LogEvent.SHARED }),
    DELETED(R.string.report_deleted, { it.event == LogEvent.DELETED || it.event == LogEvent.OLDEST_DELETED }),
}

/** Ajustes > Copias de seguridad > Informe de actividad (RF-BCK-012). */
@Composable
fun BackupReportScreen(viewModel: BackupReportViewModel, onBack: () -> Unit) {
    val loaded by viewModel.entries.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(ReportFilter.ALL) }
    Scaffold(topBar = { SubscreenTopBar(R.string.report_title, onBack) }) { padding ->
        val entries = loaded ?: return@Scaffold
        val shown = entries.filter(filter.shows)
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportFilter.entries.forEach { FilterChip(selected = it == filter, onClick = { filter = it }, label = { Text(stringResource(it.label)) }) }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (shown.isEmpty()) {
                    item { Column(Modifier.padding(16.dp)) { Detail(if (entries.isEmpty()) R.string.report_empty else R.string.report_none) } }
                }
                items(shown) { Entry(it) }
            }
        }
    }
}

@Composable
private fun Entry(entry: LogEntry) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            stringResource(if (entry.failed) entry.event.failed else entry.event.done),
            style = MaterialTheme.typography.bodyLarge,
            color = if (entry.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        val reason = entry.reason?.let { stringResource(it.text) }
        val details = listOfNotNull(
            entry.copy?.takeIf { entry.event !in MADE_NOW }?.let { stringResource(R.string.restore_copy_from, backupMoment(it)) },
            if (entry.books > 0) pluralStringResource(R.plurals.report_books, entry.books, entry.books) else null,
            when {
                reason == null || entry.failed -> reason
                entry.event == LogEvent.RESTORED -> stringResource(R.string.report_books_missing, reason)
                else -> stringResource(R.string.report_without_books, reason)
            },
        )
        details.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Text(backupMoment(entry.at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** La fecha de la copia ya es la del renglón. */
private val MADE_NOW = setOf(LogEvent.CREATED, LogEvent.AUTOMATIC, LogEvent.AUTOMATIC_IN_FOLDER)

@get:StringRes
private val LogEvent.done: Int
    get() = when (this) {
        LogEvent.CREATED -> R.string.backup_created
        LogEvent.AUTOMATIC -> R.string.report_automatic
        LogEvent.AUTOMATIC_IN_FOLDER -> R.string.report_automatic_folder
        LogEvent.IMPORTED -> R.string.report_kept
        LogEvent.SHARED -> R.string.report_share
        LogEvent.OPENED, LogEvent.RESTORED -> R.string.restore_done_title
        LogEvent.UNDONE -> R.string.restore_undone
        LogEvent.DELETED -> R.string.report_delete
        LogEvent.OLDEST_DELETED -> R.string.report_oldest_deleted
    }

@get:StringRes
private val LogEvent.failed: Int
    get() = when (this) {
        LogEvent.CREATED -> R.string.backup_failed_title
        LogEvent.AUTOMATIC -> R.string.report_automatic_failed
        LogEvent.AUTOMATIC_IN_FOLDER -> R.string.report_automatic_folder_failed
        LogEvent.IMPORTED -> R.string.report_kept_failed
        LogEvent.SHARED -> R.string.report_share_failed
        LogEvent.OPENED -> R.string.report_open_failed
        LogEvent.RESTORED -> R.string.report_restore_failed
        LogEvent.UNDONE -> R.string.report_undo_failed
        LogEvent.DELETED, LogEvent.OLDEST_DELETED -> R.string.backup_delete_failed_title
    }

@get:StringRes
private val LogReason.text: Int
    get() = when (this) {
        LogReason.NO_SPACE -> R.string.report_reason_space
        LogReason.TOO_BIG -> R.string.report_reason_too_big
        LogReason.FOLDER_UNAVAILABLE -> R.string.report_reason_folder
        LogReason.NOT_READ -> R.string.report_reason_not_read
        LogReason.NOT_VALID -> R.string.report_reason_not_valid
        LogReason.NEWER -> R.string.report_reason_newer
        LogReason.CANCELLED -> R.string.report_reason_cancelled
        LogReason.INTERRUPTED -> R.string.report_reason_interrupted
        LogReason.ONLY_IN_FOLDER -> R.string.report_reason_only_folder
        LogReason.OTHER -> R.string.report_reason_other
    }
