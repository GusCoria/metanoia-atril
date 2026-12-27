package io.github.guscoria.metanoiaatril.data.backup

import android.net.Uri
import android.util.Log
import io.github.guscoria.metanoiaatril.data.book.isOutOfSpace
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.settings.StorageSettings
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/**
 * Una copia al mes, al abrir Atril (docs/12, C-3): dentro de la app, solo con los datos, y en `respaldos`, con los libros si
 * están incluidos. Se conservan cuatro en cada sitio y los libros van solo en la más reciente (L-9).
 */
@Singleton
class AutomaticBackups @Inject constructor(
    private val archive: BackupArchive,
    private val database: AtrilDatabase,
    private val backups: BackupStore,
    private val settings: StorageSettings,
    private val log: BackupLog,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val running = Mutex()

    /** Tras un fallo se espera al día siguiente, o a que se cierre y se abra Atril: repetirlo cada vez llenaría el informe. */
    private var failedOn: LocalDate? = null

    val inFolder: Flow<Boolean> = settings.automaticInFolder

    suspend fun setInFolder(enabled: Boolean) {
        settings.setAutomaticInFolder(enabled)
        if (enabled) makeIfDue()
    }

    /** No hace nada si la de este mes ya está. En el ámbito de la app: salir de la pantalla no la interrumpe. */
    fun makeIfDue() {
        scope.launch(Dispatchers.IO) { run(LocalDateTime.now()) }
    }

    internal suspend fun run(now: LocalDateTime) {
        if (!running.tryLock()) return
        try {
            if (failedOn == now.toLocalDate()) return
            val month = YearMonth.from(now).toString()
            val folder = if (settings.automaticInFolder.first()) settings.folders.first()?.backups else null
            val missingInside = settings.automaticMonth.first() != month
            val missingInFolder = folder != null && settings.automaticFolderMonth.first() != month
            // Vacío no hay nada que guardar, y al restaurar en un teléfono nuevo la de este mes aún haría falta.
            if (!missingInside && !missingInFolder || database.backupDao().read().isEmpty) return

            val name = automaticName(now)
            val old = mutableSetOf<LocalDateTime>()
            val results = listOfNotNull(
                if (missingInside) makeInside(name, now, hasFolder = folder != null, old).also { if (it) settings.setAutomaticMonth(month) } else null,
                if (missingInFolder) makeInFolder(requireNotNull(folder), name, now, old).also { if (it) settings.setAutomaticFolderMonth(month) } else null,
            )
            old.sorted().forEach { log.add(LogEntry(LogEvent.OLDEST_DELETED, copy = it)) }
            failedOn = if (results.all { it }) null else now.toLocalDate()
        } finally {
            running.unlock()
            backups.refresh()
        }
    }

    private suspend fun makeInside(name: String, now: LocalDateTime, hasFolder: Boolean, old: MutableSet<LocalDateTime>): Boolean {
        val dir = backups.inside.apply { mkdirs() }
        val partial = File(dir, "nueva.parcial")
        val failure = try {
            archive.write(partial)
            if (!BackupArchive.isIntact(partial) || !partial.renameTo(File(dir, name))) throw IOException("La copia no está completa")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo hacer la copia automática", e)
            if (e.isOutOfSpace()) LogReason.NO_SPACE else LogReason.OTHER
        } finally {
            partial.delete()
        }
        if (failure != null) {
            log.add(LogEntry(LogEvent.AUTOMATIC, failed = true, failure, now))
            return false
        }
        backups.automaticInside().drop(KEPT).forEach { if (File(dir, it.name).delete()) old += it.createdAt }
        val withoutBooks = !hasFolder && settings.backupBooks.first()
        log.add(LogEntry(LogEvent.AUTOMATIC, reason = if (withoutBooks) LogReason.ONLY_IN_FOLDER else null, copy = now))
        return true
    }

    private suspend fun makeInFolder(folder: Uri, name: String, now: LocalDateTime, old: MutableSet<LocalDateTime>): Boolean {
        var result = backups.write(folder, name, settings.backupBooks.first())
        var withoutBooks: LogReason? = null
        // Los libros nunca dejan el mes sin copia (L-10).
        if (result is BackupNotice.Failure && result != BackupNotice.Failure.FOLDER_UNAVAILABLE && settings.backupBooks.first()) {
            withoutBooks = result.reason
            result = backups.write(folder, name, withBooks = false)
        }
        if (result !is BackupNotice.Created) {
            log.add(LogEntry(LogEvent.AUTOMATIC_IN_FOLDER, failed = true, (result as BackupNotice.Failure).reason, now))
            return false
        }
        val copies = backups.automaticIn(folder)
        copies.drop(KEPT).forEach { if (backups.deleteFile(it)) old += it.createdAt }
        // Solo si la nueva los lleva: si no, la anterior es la única que los tiene.
        if (result.books > 0) copies.take(KEPT).filter { it.books > 0 && it.createdAt < now.withSecond(0).withNano(0) }.forEach { backups.dropBooks(folder, it) }
        log.add(LogEntry(LogEvent.AUTOMATIC_IN_FOLDER, reason = withoutBooks, copy = now, books = result.books))
        return true
    }

    private companion object {
        const val TAG = "AutomaticBackups"
        const val KEPT = 4
    }
}
