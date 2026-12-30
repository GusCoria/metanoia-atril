package io.github.guscoria.metanoiaatril.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.guscoria.metanoiaatril.data.db.AtrilDatabase
import io.github.guscoria.metanoiaatril.data.db.BookDao
import io.github.guscoria.metanoiaatril.data.db.BookmarkDao
import io.github.guscoria.metanoiaatril.data.db.CollectionDao
import io.github.guscoria.metanoiaatril.data.db.FolderFileDao
import io.github.guscoria.metanoiaatril.data.db.NoteDao
import io.github.guscoria.metanoiaatril.data.db.TagDao
import io.github.guscoria.metanoiaatril.data.db.HighlightDao
import io.github.guscoria.metanoiaatril.data.db.ReadingSessionDao
import io.github.guscoria.metanoiaatril.data.settings.OldGoalsMigration
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Ámbito que vive lo mismo que la app: para escrituras que no deben cancelarse al cerrar una pantalla. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AtrilDatabase =
        AtrilDatabase.build(context, "atril.db")

    @Provides
    fun provideBookDao(database: AtrilDatabase): BookDao = database.bookDao()

    @Provides
    fun provideReadingSessionDao(database: AtrilDatabase): ReadingSessionDao = database.readingSessionDao()

    @Provides
    fun provideNoteDao(database: AtrilDatabase): NoteDao = database.noteDao()

    @Provides
    fun provideTagDao(database: AtrilDatabase): TagDao = database.tagDao()

    @Provides
    fun provideHighlightDao(database: AtrilDatabase): HighlightDao = database.highlightDao()

    @Provides
    fun provideBookmarkDao(database: AtrilDatabase): BookmarkDao = database.bookmarkDao()

    @Provides
    fun provideCollectionDao(database: AtrilDatabase): CollectionDao = database.collectionDao()

    @Provides
    fun provideFolderFileDao(database: AtrilDatabase): FolderFileDao = database.folderFileDao()

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(migrations = listOf(OldGoalsMigration)) { context.preferencesDataStoreFile("settings") }

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
