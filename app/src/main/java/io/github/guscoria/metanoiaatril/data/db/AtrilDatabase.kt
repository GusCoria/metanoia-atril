package io.github.guscoria.metanoiaatril.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [BookEntity::class],
    version = 2,
    exportSchema = true,
    // 1 → 2: añade la última posición de la lectura en voz alta (tts_locator_json).
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AtrilDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
}
