package io.github.guscoria.metanoiaatril.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [BookEntity::class], version = 1, exportSchema = true)
abstract class AtrilDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
}
