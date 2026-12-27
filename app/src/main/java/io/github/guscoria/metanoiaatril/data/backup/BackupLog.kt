package io.github.guscoria.metanoiaatril.data.backup

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** Los nombres se guardan en el teléfono: no cambiarlos. */
enum class LogEvent { CREATED, AUTOMATIC, AUTOMATIC_IN_FOLDER, IMPORTED, SHARED, OPENED, RESTORED, UNDONE, DELETED, OLDEST_DELETED }

/** Por qué algo falló o quedó a medias. Los nombres se guardan en el teléfono: no cambiarlos. */
enum class LogReason { NO_SPACE, TOO_BIG, FOLDER_UNAVAILABLE, NOT_READ, NOT_VALID, NEWER, CANCELLED, INTERRUPTED, ONLY_IN_FOLDER, OTHER }

/** [copy]: de cuándo es la copia. [books]: los que llevaba o volvieron. Sin [failed], [reason] dice por qué faltaron libros. */
data class LogEntry(
    val event: LogEvent,
    val failed: Boolean = false,
    val reason: LogReason? = null,
    val copy: LocalDateTime? = null,
    val books: Int = 0,
    val at: LocalDateTime = LocalDateTime.now(),
)

/** El informe de actividad de las copias (RF-BCK-012, docs/12). Solo está en este teléfono: no va en las copias. */
@Singleton
class BackupLog @Inject constructor(@ApplicationContext context: Context) {
    private val file = AtomicFile(File(context.filesDir, "backup-log.jsonl"))
    private val lock = Mutex()
    private val changes = MutableStateFlow(0)

    /** De lo más reciente a lo más antiguo. */
    val entries: Flow<List<LogEntry>> = changes.map { lock.withLock { lines() }.mapNotNull(::entry).asReversed() }.flowOn(Dispatchers.IO)

    /** Que no se pueda anotar nunca detiene lo que se anota. */
    suspend fun add(entry: LogEntry) = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            try {
                write((lines() + json(entry)).takeLast(MAX_ENTRIES))
            } catch (e: IOException) {
                Log.w(TAG, "No se pudo anotar en el informe", e)
            }
        }
        changes.update { it + 1 }
    }

    private fun lines(): List<String> = try {
        file.readFully().decodeToString().lines().filter(String::isNotBlank)
    } catch (_: FileNotFoundException) {
        emptyList()
    } catch (e: IOException) {
        Log.w(TAG, "No se puede leer el informe", e)
        emptyList()
    }

    private fun write(lines: List<String>) {
        val output = file.startWrite()
        try {
            output.write(lines.joinToString("\n").encodeToByteArray())
            file.finishWrite(output)
        } catch (e: IOException) {
            file.failWrite(output)
            throw e
        }
    }

    private fun json(entry: LogEntry): String = JSONObject()
        .put("at", entry.at.toString())
        .put("event", entry.event.name)
        .put("failed", entry.failed)
        .put("books", entry.books)
        .putOpt("reason", entry.reason?.name)
        .putOpt("copy", entry.copy?.toString())
        .toString()

    /** null si la línea está dañada o es de una versión más nueva. */
    private fun entry(line: String): LogEntry? = try {
        val json = JSONObject(line)
        LogEntry(
            event = LogEvent.valueOf(json.getString("event")),
            failed = json.getBoolean("failed"),
            reason = json.optString("reason").ifEmpty { null }?.let(LogReason::valueOf),
            copy = json.optString("copy").ifEmpty { null }?.let(LocalDateTime::parse),
            books = json.getInt("books"),
            at = LocalDateTime.parse(json.getString("at")),
        )
    } catch (e: JSONException) {
        Log.w(TAG, "Una línea del informe no es válida", e)
        null
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "Una línea del informe no se entiende", e)
        null
    } catch (e: DateTimeParseException) {
        Log.w(TAG, "Una fecha del informe no es válida", e)
        null
    }

    private companion object {
        const val TAG = "BackupLog"
        const val MAX_ENTRIES = 200
    }
}
