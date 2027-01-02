package dev.sonara.player.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        QueueMetaEntity::class,
        QueueItemEntity::class,
        PlayEventEntity::class,
        AudioFeatureEntity::class,
        TrackLoudnessEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class SonaraDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun playEventDao(): PlayEventDao
    abstract fun audioFeatureDao(): AudioFeatureDao
    abstract fun loudnessDao(): LoudnessDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_loudness` (`songId` INTEGER NOT NULL, `gainDb` REAL NOT NULL, `peakDb` REAL, `source` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE queue_meta ADD COLUMN explicitSongIds TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Seeds the single queue-meta row so Flow always emits a snapshot. */
        val SeedCallback = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT OR IGNORE INTO queue_meta(id, currentIndex, shuffle, repeatMode, positionMs) VALUES(1, 0, 0, 0, 0)",
                )
            }
        }
    }
}
