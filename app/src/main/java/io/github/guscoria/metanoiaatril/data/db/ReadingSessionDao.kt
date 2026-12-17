package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface ReadingSessionDao {
    /** La sesión en curso se reescribe según avanza. */
    @Upsert
    suspend fun save(session: ReadingSessionEntity)

    @Query("SELECT * FROM reading_sessions ORDER BY started_at")
    suspend fun getAll(): List<ReadingSessionEntity>
}
