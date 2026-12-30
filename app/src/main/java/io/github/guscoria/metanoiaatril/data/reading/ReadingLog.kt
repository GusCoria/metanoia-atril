package io.github.guscoria.metanoiaatril.data.reading

import android.os.SystemClock
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionDao
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionEntity
import io.github.guscoria.metanoiaatril.data.db.SessionKind
import io.github.guscoria.metanoiaatril.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Registro de las sesiones de lectura. Los datos no salen del dispositivo. */
@Singleton
class ReadingLog @Inject constructor(
    private val dao: ReadingSessionDao,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) {
    private val writes = Mutex()

    fun observeAll(): Flow<List<ReadingSessionEntity>> = dao.observeAll()

    fun meter(bookHash: String, kind: SessionKind) =
        SessionMeter(SystemClock::elapsedRealtime, System::currentTimeMillis, resumesOnTurn = kind == SessionKind.READ) { progress ->
            val session = ReadingSessionEntity(bookHash, kind, progress.startedAt, progress.durationMs, progress.pages)
            // UNDISPATCHED: se ponen en cola en el orden de llegada, y un valor antiguo no pisa a uno nuevo.
            applicationScope.launch(start = CoroutineStart.UNDISPATCHED) { writes.withLock { dao.save(session) } }
        }
}
