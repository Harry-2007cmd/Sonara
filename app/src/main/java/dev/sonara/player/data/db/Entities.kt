package dev.sonara.player.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [Index(value = ["fingerprint"], unique = true), Index(value = ["artist"]), Index(value = ["album"])],
)
data class SongEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val year: Int?,
    val trackNumber: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAdded: Long,
    val relativePath: String,
    val folderName: String,
    val artPath: String?,
    val fingerprint: String,
    val isPlayable: Boolean = true,
    val metadataSource: String = "unknown",
    @ColumnInfo(defaultValue = "0")
    val isHidden: Boolean = false,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index(value = ["playlistId", "position"])],
)
data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: Long,
    val position: Int,
)

@Entity(tableName = "queue_meta")
data class QueueMetaEntity(
    @PrimaryKey val id: Int = 1,
    val currentIndex: Int = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val positionMs: Long = 0L,
    val explicitSongIds: String = "",
)

@Entity(tableName = "queue_items", primaryKeys = ["queueId", "songId"])
data class QueueItemEntity(
    val queueId: Int = 1,
    val songId: Long,
    val position: Int,
)

@Entity(tableName = "play_events")
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val type: String,
    val timestamp: Long,
    val completionRatio: Float,
    val hourOfDay: Int,
)

@Entity(tableName = "audio_features")
data class AudioFeatureEntity(
    @PrimaryKey val songId: Long,
    val label: String,
    val confidence: Float,
    val embedding: ByteArray?,
    val energy: Float?,
    val tempo: Float?,
)

@Entity(tableName = "track_loudness")
data class TrackLoudnessEntity(
    @PrimaryKey val songId: Long,
    val gainDb: Float,
    val peakDb: Float?,
    val source: String,
    val updatedAt: Long,
) {
    companion object {
        const val SOURCE_TAG = "tag"
        const val SOURCE_ANALYSIS = "analysis"
        const val SOURCE_UNAVAILABLE = "unavailable"
    }
}

data class MissingLoudness(val songId: Long, val uri: String)

/** Projection used by the grouping queries (artist/album/genre/folder). */
data class GroupProjection(
    val key: String,
    val displayName: String,
    val songCount: Int,
    val artPath: String?,
)

data class PlaylistProjection(
    val id: Long,
    val name: String,
    val songCount: Int,
    val createdAt: Long,
)

data class CountProjection(val count: Int)

data class FingerprintProjection(val fingerprint: String)
