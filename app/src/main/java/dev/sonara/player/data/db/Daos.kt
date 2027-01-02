package dev.sonara.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs WHERE isHidden = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT COUNT(*) FROM songs WHERE isHidden = 0")
    fun observeCount(): Flow<Int>

    @Query(
        """
        SELECT * FROM songs
        WHERE isHidden = 0
          AND (title LIKE '%' || :query || '%'
            OR artist LIKE '%' || :query || '%'
            OR album LIKE '%' || :query || '%'
            OR genre LIKE '%' || :query || '%'
            OR relativePath LIKE '%' || :query || '%')
        ORDER BY title COLLATE NOCASE ASC
        """,
    )
    fun search(query: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun byId(id: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE isHidden = 0 ORDER BY dateAdded DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isHidden = 0 AND isPlayable = 1 ORDER BY RANDOM() LIMIT :limit")
    suspend fun random(limit: Int): List<SongEntity>

    @Query("SELECT * FROM songs WHERE isHidden = 0 AND isPlayable = 1 ORDER BY title COLLATE NOCASE ASC")
    suspend fun allPlayable(): List<SongEntity>

    @Query("SELECT fingerprint FROM songs")
    suspend fun allFingerprints(): List<String>

    @Query("SELECT uri FROM songs WHERE isHidden = 1")
    suspend fun hiddenUris(): List<String>

    @Query("SELECT * FROM songs WHERE isHidden = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeHidden(): Flow<List<SongEntity>>

    @Query("UPDATE songs SET isHidden = :hidden WHERE id IN (:ids)")
    suspend fun setHidden(ids: List<Long>, hidden: Boolean)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Upsert
    suspend fun upsert(song: SongEntity)

    @Query("UPDATE songs SET isPlayable = 0 WHERE id IN (:ids)")
    suspend fun markMissing(ids: List<Long>)

    @Query("UPDATE songs SET isPlayable = 1 WHERE fingerprint IN (:fingerprints)")
    suspend fun markPresent(fingerprints: List<String>)

    @Query("SELECT artist AS `key`, artist AS displayName, COUNT(*) AS songCount, MAX(artPath) AS artPath FROM songs WHERE isHidden = 0 AND artist != '' GROUP BY artist ORDER BY artist COLLATE NOCASE ASC")
    fun observeArtists(): Flow<List<GroupProjection>>

    @Query("SELECT album AS `key`, album AS displayName, COUNT(*) AS songCount, MAX(artPath) AS artPath FROM songs WHERE isHidden = 0 AND album != '' GROUP BY album ORDER BY album COLLATE NOCASE ASC")
    fun observeAlbums(): Flow<List<GroupProjection>>

    @Query("SELECT genre AS `key`, genre AS displayName, COUNT(*) AS songCount, MAX(artPath) AS artPath FROM songs WHERE isHidden = 0 AND genre != '' GROUP BY genre ORDER BY genre COLLATE NOCASE ASC")
    fun observeGenres(): Flow<List<GroupProjection>>

    /**
     * Unified genre/style grouping. Tagged genres win; predicted styles fill the gaps so one tab
     * covers both sources without duplicating songs.
     */
    @Query(
        """
        SELECT COALESCE(NULLIF(s.genre, ''), NULLIF(af.label, '')) AS `key`,
               COALESCE(NULLIF(s.genre, ''), NULLIF(af.label, '')) AS displayName,
               COUNT(*) AS songCount,
               MAX(s.artPath) AS artPath
        FROM songs s
        LEFT JOIN audio_features af ON af.songId = s.id
        WHERE s.isHidden = 0
          AND COALESCE(NULLIF(s.genre, ''), NULLIF(af.label, '')) IS NOT NULL
          AND COALESCE(NULLIF(s.genre, ''), NULLIF(af.label, '')) != ''
        GROUP BY `key`
        ORDER BY `key` COLLATE NOCASE ASC
        """,
    )
    fun observeStyles(): Flow<List<GroupProjection>>

    @Query(
        """
        SELECT s.* FROM songs s
        LEFT JOIN audio_features af ON af.songId = s.id
        WHERE s.isHidden = 0
          AND COALESCE(NULLIF(s.genre, ''), NULLIF(af.label, '')) = :key
        ORDER BY s.title COLLATE NOCASE ASC
        """,
    )
    fun songsOfStyle(key: String): Flow<List<SongEntity>>

    @Query(
        """
        SELECT s.* FROM songs s
        LEFT JOIN audio_features af ON af.songId = s.id
        WHERE s.isHidden = 0
          AND (s.genre IS NULL OR s.genre = '') AND s.isPlayable = 1
          AND (af.songId IS NULL OR af.label IS NULL OR af.label = '')
        """,
    )
    suspend fun songsNeedingStyle(): List<SongEntity>

    @Query("SELECT relativePath AS `key`, folderName AS displayName, COUNT(*) AS songCount, MAX(artPath) AS artPath FROM songs WHERE isHidden = 0 AND relativePath != '' GROUP BY relativePath ORDER BY relativePath COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<GroupProjection>>

    @Query("SELECT * FROM songs WHERE isHidden = 0 AND artist = :key ORDER BY title COLLATE NOCASE ASC")
    fun songsOfArtist(key: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isHidden = 0 AND album = :key ORDER BY trackNumber ASC, title COLLATE NOCASE ASC")
    fun songsOfAlbum(key: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isHidden = 0 AND genre = :key ORDER BY title COLLATE NOCASE ASC")
    fun songsOfGenre(key: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isHidden = 0 AND relativePath = :key ORDER BY title COLLATE NOCASE ASC")
    fun songsOfFolder(key: String): Flow<List<SongEntity>>
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id AS id, p.name AS name, p.createdAt AS createdAt,
               (SELECT COUNT(*)
                FROM playlist_songs ps
                INNER JOIN songs s ON s.id = ps.songId
                WHERE ps.playlistId = p.id AND s.isHidden = 0) AS songCount
        FROM playlists p
        ORDER BY p.createdAt DESC
        """,
    )
    fun observePlaylists(): Flow<List<PlaylistProjection>>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON ps.songId = s.id
        WHERE ps.playlistId = :playlistId AND s.isHidden = 0
        ORDER BY ps.position ASC
        """,
    )
    fun observeSongs(playlistId: Long): Flow<List<SongEntity>>

    @Insert
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylistRow(id: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :id")
    suspend fun deletePlaylistSongs(id: Long)

    @Transaction
    suspend fun deletePlaylist(id: Long) {
        deletePlaylistSongs(id)
        deletePlaylistRow(id)
    }

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSong(ref: PlaylistSongEntity)

    @Transaction
    suspend fun addSongs(playlistId: Long, songIds: List<Long>) {
        var position = nextPosition(playlistId)
        for (songId in songIds) {
            insertSong(PlaylistSongEntity(playlistId, songId, position))
            position++
        }
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSong(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE songId IN (:songIds)")
    suspend fun removeSongsFromAllPlaylists(songIds: List<Long>)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearSongs(playlistId: Long)

    @Transaction
    suspend fun reorder(playlistId: Long, orderedSongIds: List<Long>) {
        clearSongs(playlistId)
        orderedSongIds.forEachIndexed { position, songId ->
            insertSong(PlaylistSongEntity(playlistId, songId, position))
        }
    }
}

@Dao
interface QueueDao {
    @Query("SELECT * FROM queue_meta WHERE id = 1")
    fun observeMeta(): Flow<QueueMetaEntity?>

    @Query("SELECT * FROM queue_items WHERE queueId = 1 ORDER BY position ASC")
    fun observeItems(): Flow<List<QueueItemEntity>>

    @Query("DELETE FROM queue_items WHERE queueId = 1")
    suspend fun clearItems()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveItems(items: List<QueueItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMeta(meta: QueueMetaEntity)

    @Transaction
    suspend fun replace(items: List<QueueItemEntity>, meta: QueueMetaEntity) {
        clearItems()
        if (items.isNotEmpty()) saveItems(items)
        saveMeta(meta)
    }
}

@Dao
interface PlayEventDao {
    @Insert
    suspend fun insert(event: PlayEventEntity)

    @Query("SELECT * FROM play_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PlayEventEntity>>

    @Query("SELECT * FROM play_events ORDER BY timestamp DESC")
    suspend fun all(): List<PlayEventEntity>

    @Query("DELETE FROM play_events WHERE songId IN (:songIds)")
    suspend fun deleteBySongIds(songIds: List<Long>)
}

@Dao
interface AudioFeatureDao {
    @Upsert
    suspend fun upsert(feature: AudioFeatureEntity)

    @Upsert
    suspend fun upsertAll(features: List<AudioFeatureEntity>)

    @Query("SELECT * FROM audio_features WHERE songId = :songId")
    suspend fun bySong(songId: Long): AudioFeatureEntity?

    @Query("SELECT * FROM audio_features")
    fun observeAll(): Flow<List<AudioFeatureEntity>>

    @Query("DELETE FROM audio_features WHERE songId IN (:songIds)")
    suspend fun deleteBySongIds(songIds: List<Long>)
}

@Dao
interface LoudnessDao {
    @Query("SELECT * FROM track_loudness")
    fun observeAll(): Flow<List<TrackLoudnessEntity>>

    @Query(
        """
        SELECT s.id AS songId, s.uri AS uri
        FROM songs s
        LEFT JOIN track_loudness l ON l.songId = s.id
        WHERE l.songId IS NULL AND s.isPlayable = 1 AND s.isHidden = 0
        ORDER BY s.id ASC
        LIMIT :limit
        """,
    )
    suspend fun songsMissing(limit: Int): List<MissingLoudness>

    @Upsert
    suspend fun upsert(row: TrackLoudnessEntity)

    @Query("DELETE FROM track_loudness WHERE songId IN (:songIds)")
    suspend fun deleteBySongIds(songIds: List<Long>)

    @Query(
        """
        SELECT COUNT(*) FROM track_loudness l
        INNER JOIN songs s ON s.id = l.songId
        WHERE s.isHidden = 0 AND s.isPlayable = 1 AND l.source != 'unavailable'
        """,
    )
    fun observeMeasuredCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM songs WHERE isHidden = 0 AND isPlayable = 1")
    fun observePlayableCount(): Flow<Int>
}
