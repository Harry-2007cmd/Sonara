package dev.sonara.player.data.repository

import dev.sonara.player.data.model.AudioFeatureModel
import dev.sonara.player.data.model.DeleteSongsResult
import dev.sonara.player.data.model.GroupItem
import dev.sonara.player.data.model.PlayEventModel
import dev.sonara.player.data.model.PlaylistInfo
import dev.sonara.player.data.model.QueueSnapshot
import dev.sonara.player.data.model.Song
import kotlinx.coroutines.flow.Flow

interface MusicRepository {
    fun observeSongs(): Flow<List<Song>>
    fun observeSongCount(): Flow<Int>
    fun searchSongs(query: String): Flow<List<Song>>
    fun observeArtists(): Flow<List<GroupItem>>
    fun observeAlbums(): Flow<List<GroupItem>>
    fun observeGenres(): Flow<List<GroupItem>>
    fun observeStyles(): Flow<List<GroupItem>>
    fun observeFolders(): Flow<List<GroupItem>>
    fun songsOfArtist(key: String): Flow<List<Song>>
    fun songsOfAlbum(key: String): Flow<List<Song>>
    fun songsOfGenre(key: String): Flow<List<Song>>
    fun songsOfStyle(key: String): Flow<List<Song>>
    fun songsOfFolder(key: String): Flow<List<Song>>
    fun observeRecentSongs(limit: Int): Flow<List<Song>>

    suspend fun getSongs(ids: List<Long>): List<Song>
    suspend fun allPlayableSongs(): List<Song>
    suspend fun allFingerprints(): List<String>
    suspend fun upsertSongs(songs: List<Song>)
    suspend fun markMissing(ids: List<Long>)
    suspend fun markPresent(fingerprints: List<String>)

    fun observeHiddenSongs(): Flow<List<Song>>
    suspend fun hiddenUris(): List<String>
    suspend fun hideSongs(songIds: List<Long>)
    suspend fun unhideSongs(songIds: List<Long>)
    suspend fun deleteSongsPermanently(songs: List<Song>): DeleteSongsResult

    fun observePlaylists(): Flow<List<PlaylistInfo>>
    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>>
    suspend fun createPlaylist(name: String): Long
    suspend fun renamePlaylist(id: Long, name: String)
    suspend fun deletePlaylist(id: Long)
    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>)
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)
    suspend fun reorderPlaylist(playlistId: Long, orderedSongIds: List<Long>)

    fun observeQueue(): Flow<QueueSnapshot>
    suspend fun saveQueue(snapshot: QueueSnapshot)

    fun observePlayEvents(): Flow<List<PlayEventModel>>
    suspend fun logPlayEvent(songId: Long, type: String, completionRatio: Float)

    fun observeAudioFeatures(): Flow<List<AudioFeatureModel>>
    suspend fun songsNeedingStyle(): List<Song>
    suspend fun saveAudioFeatures(features: List<AudioFeatureModel>)
}
