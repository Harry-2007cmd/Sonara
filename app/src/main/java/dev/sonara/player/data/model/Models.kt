package dev.sonara.player.data.model

/**
 * UI/domain representation of one indexed audio file. The URI is the SAF document URI returned by
 * the folder picker, so playback keeps working without copying files into app storage.
 */
data class Song(
    val id: Long = 0,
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
    val isHidden: Boolean = false,
)

data class GroupItem(
    val key: String,
    val displayName: String,
    val songCount: Int,
    val artPath: String? = null,
)

data class PlaylistInfo(
    val id: Long,
    val name: String,
    val songCount: Int,
    val createdAt: Long,
)

data class QueueSnapshot(
    val songIds: List<Long> = emptyList(),
    val currentIndex: Int = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val positionMs: Long = 0L,
    /** Songs the user explicitly queued with "Add to queue" or "Play next". */
    val explicitSongIds: List<Long> = emptyList(),
)

data class PlayEventModel(
    val id: Long = 0,
    val songId: Long,
    val type: String,
    val timestamp: Long,
    val completionRatio: Float,
    val hourOfDay: Int,
)

/** On-device classification/recommendation features for one song. */
data class AudioFeatureModel(
    val songId: Long,
    val label: String,
    val confidence: Float,
    val embedding: ByteArray?,
    val energy: Float?,
    val tempo: Float?,
)

data class PlayerUiState(
    val isConnected: Boolean = false,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    /** Full playback list; not the user-visible queue. */
    val queue: List<Song> = emptyList(),
    /** Only songs explicitly added via "Add to queue" or "Play next", in upcoming order. */
    val manualQueue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val error: String? = null,
)

data class IndexResult(
    val discovered: Int = 0,
    val inserted: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
)

data class DeleteSongsResult(
    val deletedIds: List<Long> = emptyList(),
    val failed: Int = 0,
) {
    val deleted: Int get() = deletedIds.size
}
