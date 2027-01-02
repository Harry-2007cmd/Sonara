package dev.sonara.player.di

import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.room.Room
import androidx.work.WorkerFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sonara.player.data.db.LoudnessDao
import dev.sonara.player.data.db.SonaraDatabase
import dev.sonara.player.data.repository.DefaultMusicRepository
import dev.sonara.player.data.repository.MusicRepository
import dev.sonara.player.playback.PlayerController
import dev.sonara.player.playback.SonaraPlayerController
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {
    @Binds
    @Singleton
    abstract fun bindMusicRepository(impl: DefaultMusicRepository): MusicRepository

    @Binds
    @Singleton
    abstract fun bindPlayerController(impl: SonaraPlayerController): PlayerController
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SonaraDatabase =
        Room.databaseBuilder(context, SonaraDatabase::class.java, "sonara.db")
            .addMigrations(SonaraDatabase.MIGRATION_1_2, SonaraDatabase.MIGRATION_2_3, SonaraDatabase.MIGRATION_3_4)
            .addCallback(SonaraDatabase.SeedCallback)
            .build()

    @Provides
    fun provideLoudnessDao(database: SonaraDatabase): LoudnessDao = database.loudnessDao()

    @Provides
    @Singleton
    fun provideWorkerFactory(hiltWorkerFactory: HiltWorkerFactory): WorkerFactory = hiltWorkerFactory
}
