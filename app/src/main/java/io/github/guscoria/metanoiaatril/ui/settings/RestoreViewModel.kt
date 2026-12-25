package io.github.guscoria.metanoiaatril.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.guscoria.metanoiaatril.data.backup.BackupFolder
import io.github.guscoria.metanoiaatril.data.backup.BackupMerge
import io.github.guscoria.metanoiaatril.data.backup.BackupRestore
import io.github.guscoria.metanoiaatril.data.backup.BackupStore
import io.github.guscoria.metanoiaatril.data.backup.BookEpub
import io.github.guscoria.metanoiaatril.data.backup.BookProgress
import io.github.guscoria.metanoiaatril.data.backup.Conflict
import io.github.guscoria.metanoiaatril.data.backup.OpenedBackup
import io.github.guscoria.metanoiaatril.data.backup.RestoreNotice
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** La copia abierta y lo que se ha elegido hasta ahora. */
data class RestorePlan(
    val backup: OpenedBackup,
    private val withoutDeleted: BackupMerge,
    private val withDeleted: BackupMerge,
    /** «Recuperar también lo que borraste». */
    val recover: Boolean = false,
    val settings: Boolean,
    /** Conflicto que se está preguntando; null en la vista previa. */
    val step: Int? = null,
    /** Por conflicto resuelto, si gana la copia. */
    val choices: Map<String, Boolean> = emptyMap(),
) {
    val merge get() = if (recover) withDeleted else withoutDeleted
    val conflict: Conflict? get() = step?.let(merge.conflicts::get)

    /** Los libros que llegarán con su archivo; los que ya lo tienen aquí no se tocan (L-4). */
    val arriving: List<BookEpub> get() = backup.books.filter { it.hash in merge.activeBooks && it.hash !in backup.present }

    /** Los de la copia que ya tienen aquí su archivo. */
    val alreadyHere: Int get() = backup.books.count { it.hash in backup.present }

    /** Los que vuelven sin archivo, porque la copia tampoco lo lleva. */
    val withoutFile: Int
        get() {
            val withFile = backup.books.map { it.hash }.toSet() + backup.present
            return backup.data.books.count { it.deletedAt == null && it.contentHash in merge.activeBooks && it.contentHash !in withFile }
        }
}

/** Ajustes > Copias de seguridad > Restaurar una copia (docs/12, etapa 3). */
@HiltViewModel
class RestoreViewModel @Inject constructor(backups: BackupStore, private val restore: BackupRestore) : ViewModel() {

    /** null hasta leer la carpeta. */
    val folder: StateFlow<BackupFolder?> = backups.folder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val undoable: StateFlow<LocalDateTime?> = restore.undoable.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val working: StateFlow<Boolean> = restore.working

    /** Los libros que se están guardando, con los datos ya restaurados. */
    val progress: StateFlow<BookProgress?> = restore.progress

    fun cancelBooks() = restore.cancelBooks()

    val notice: StateFlow<RestoreNotice?> = restore.notice

    private val _opening = MutableStateFlow(false)

    /** Se está comprobando la copia elegida. */
    val opening: StateFlow<Boolean> = _opening.asStateFlow()

    private val _plan = MutableStateFlow<RestorePlan?>(null)
    val plan: StateFlow<RestorePlan?> = _plan.asStateFlow()

    /** [password]: la que se ha escrito para una copia que la pide. */
    fun open(uri: Uri, password: String? = null) {
        if (!_opening.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                val backup = restore.open(uri, password) ?: return@launch
                _plan.value = withContext(Dispatchers.Default) {
                    val now = System.currentTimeMillis()
                    RestorePlan(
                        backup,
                        withoutDeleted = BackupMerge(backup.here, backup.data, recover = false, now),
                        withDeleted = BackupMerge(backup.here, backup.data, recover = true, now),
                        settings = backup.here.isEmpty,
                    )
                }
            } finally {
                _opening.value = false
            }
        }
    }

    // Cambia qué se pregunta: lo ya resuelto se vuelve a elegir.
    fun setRecover(recover: Boolean) = _plan.update { it?.copy(recover = recover, choices = emptyMap()) }

    fun setSettings(settings: Boolean) = _plan.update { it?.copy(settings = settings) }

    /** De la vista previa al primer conflicto; si no hay ninguno, restaura. */
    fun start() = advance { it }

    /** Resuelve el conflicto a la vista y pasa al siguiente; tras el último, restaura. */
    fun resolve(fromCopy: Boolean) = advance { plan -> plan.copy(choices = plan.choices + (requireNotNull(plan.conflict).id to fromCopy)) }

    /** En este conflicto y en los que quedan, la versión más reciente. */
    fun useNewest() {
        val plan = _plan.value ?: return
        val left = plan.merge.conflicts.drop(plan.step ?: 0)
        apply(plan.copy(choices = plan.choices + left.associate { it.id to it.copyIsNewer }))
    }

    private fun advance(change: (RestorePlan) -> RestorePlan) {
        val plan = change(_plan.value ?: return)
        val next = plan.step?.plus(1) ?: 0
        if (next < plan.merge.conflicts.size) _plan.value = plan.copy(step = next) else apply(plan)
    }

    private fun apply(plan: RestorePlan) {
        _plan.value = null
        restore.restore(plan.backup, plan.recover, plan.settings, fromCopy = plan.choices.filterValues { it }.keys)
    }

    /** Al conflicto anterior, a la vista previa o a la lista. */
    fun back() = _plan.update { plan ->
        when (val step = plan?.step) {
            null -> null
            else -> plan.copy(step = if (step == 0) null else step - 1)
        }
    }

    fun undo() = restore.undo()

    fun dismissNotice() = restore.dismissNotice()
}
