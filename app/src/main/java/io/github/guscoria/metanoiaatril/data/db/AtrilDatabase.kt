package io.github.guscoria.metanoiaatril.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [BookEntity::class],
    version = 3,
    exportSchema = true,
    // 1 → 2: añade la última posición de la lectura en voz alta (tts_locator_json).
    // 2 → 3: añade la fecha en que se terminó el libro (finished_at).
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AtrilDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
}
