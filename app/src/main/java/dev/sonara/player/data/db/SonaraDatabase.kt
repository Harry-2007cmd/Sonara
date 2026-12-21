package dev.sonara.player.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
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
    ],
    version = 1,
    exportSchema = false,
)
abstract class SonaraDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun playEventDao(): PlayEventDao
    abstract fun audioFeatureDao(): AudioFeatureDao

    companion object {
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
