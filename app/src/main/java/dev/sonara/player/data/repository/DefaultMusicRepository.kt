package dev.sonara.player.data.repository

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sonara.player.data.db.AudioFeatureDao
import dev.sonara.player.data.db.AudioFeatureEntity
import dev.sonara.player.data.db.GroupProjection
import dev.sonara.player.data.db.PlaylistDao
import dev.sonara.player.data.db.PlaylistEntity
import dev.sonara.player.data.db.PlaylistProjection
import dev.sonara.player.data.db.PlayEventDao
import dev.sonara.player.data.db.PlayEventEntity
import dev.sonara.player.data.db.QueueDao
import dev.sonara.player.data.db.QueueItemEntity
import dev.sonara.player.data.db.QueueMetaEntity
import dev.sonara.player.data.db.SongDao
import dev.sonara.player.data.db.SongEntity
import dev.sonara.player.data.db.SonaraDatabase
import dev.sonara.player.data.model.AudioFeatureModel
import dev.sonara.player.data.model.DeleteSongsResult
import dev.sonara.player.data.model.GroupItem
import dev.sonara.player.data.model.PlayEventModel
import dev.sonara.player.data.model.PlaylistInfo
import dev.sonara.player.data.model.QueueSnapshot
import dev.sonara.player.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultMusicRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    database: SonaraDatabase,
) : MusicRepository {
    private val songDao: SongDao = database.songDao()
    private val playlistDao: PlaylistDao = database.playlistDao()
    private val queueDao: QueueDao = database.queueDao()
    private val playEventDao: PlayEventDao = database.playEventDao()
    private val audioFeatureDao: AudioFeatureDao = database.audioFeatureDao()

    override fun observeSongs(): Flow<List<Song>> = songDao.observeAll().map { list -> list.map(SongEntity::toModel) }

    override fun observeSongCount(): Flow<Int> = songDao.observeCount()

    override fun searchSongs(query: String): Flow<List<Song>> =
        songDao.search(query.trim()).map { list -> list.map(SongEntity::toModel) }

    override fun observeArtists(): Flow<List<GroupItem>> = songDao.observeArtists().map { list -> list.map(GroupProjection::toModel) }

    override fun observeAlbums(): Flow<List<GroupItem>> = songDao.observeAlbums().map { list -> list.map(GroupProjection::toModel) }

    override fun observeGenres(): Flow<List<GroupItem>> = songDao.observeGenres().map { list -> list.map(GroupProjection::toModel) }

    override fun observeStyles(): Flow<List<GroupItem>> = songDao.observeStyles().map { list -> list.map(GroupProjection::toModel) }

    override fun observeFolders(): Flow<List<GroupItem>> = songDao.observeFolders().map { list -> list.map(GroupProjection::toModel) }

    override fun songsOfArtist(key: String): Flow<List<Song>> = songDao.songsOfArtist(key).map { it.map(SongEntity::toModel) }

    override fun songsOfAlbum(key: String): Flow<List<Song>> = songDao.songsOfAlbum(key).map { it.map(SongEntity::toModel) }

    override fun songsOfGenre(key: String): Flow<List<Song>> = songDao.songsOfGenre(key).map { it.map(SongEntity::toModel) }

    override fun songsOfStyle(key: String): Flow<List<Song>> = songDao.songsOfStyle(key).map { it.map(SongEntity::toModel) }

    override fun songsOfFolder(key: String): Flow<List<Song>> = songDao.songsOfFolder(key).map { it.map(SongEntity::toModel) }

    override fun observeRecentSongs(limit: Int): Flow<List<Song>> =
        songDao.observeRecent(limit).map { it.map(SongEntity::toModel) }

    override suspend fun getSongs(ids: List<Long>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        // Respect SQLite's bound-parameter limit for large libraries.
        return ids.distinct().chunked(500).flatMap { chunk -> songDao.byIds(chunk) }.map(SongEntity::toModel)
    }

    override suspend fun allPlayableSongs(): List<Song> = songDao.allPlayable().map(SongEntity::toModel)

    override suspend fun allFingerprints(): List<String> = songDao.allFingerprints()

    override suspend fun upsertSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        songs.chunked(200).forEach { chunk -> songDao.upsertAll(chunk.map(Song::toEntity)) }
    }

    override suspend fun markMissing(ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(500).forEach { chunk -> songDao.markMissing(chunk) }
    }

    override suspend fun markPresent(fingerprints: List<String>) {
        if (fingerprints.isEmpty()) return
        fingerprints.chunked(500).forEach { chunk -> songDao.markPresent(chunk) }
    }

    override fun observeHiddenSongs(): Flow<List<Song>> =
        songDao.observeHidden().map { list -> list.map(SongEntity::toModel) }

    override suspend fun hiddenUris(): List<String> = songDao.hiddenUris()

    override suspend fun hideSongs(songIds: List<Long>) {
        val ids = songIds.distinct()
        if (ids.isEmpty()) return
        ids.chunked(500).forEach { chunk ->
            songDao.setHidden(chunk, hidden = true)
            playlistDao.removeSongsFromAllPlaylists(chunk)
        }
    }

    override suspend fun unhideSongs(songIds: List<Long>) {
        val ids = songIds.distinct()
        if (ids.isEmpty()) return
        ids.chunked(500).forEach { chunk -> songDao.setHidden(chunk, hidden = false) }
    }

    override suspend fun deleteSongsPermanently(songs: List<Song>): DeleteSongsResult =
        withContext(Dispatchers.IO) {
            if (songs.isEmpty()) return@withContext DeleteSongsResult()
            var deleted = 0
            var failed = 0
            val deletedIds = ArrayList<Long>(songs.size)
            for (song in songs) {
                if (deleteAudioFile(song.uri)) {
                    deletedIds += song.id
                    deleted++
                } else {
                    failed++
                }
            }
            if (deletedIds.isNotEmpty()) {
                deletedIds.chunked(500).forEach { chunk ->
                    playlistDao.removeSongsFromAllPlaylists(chunk)
                    audioFeatureDao.deleteBySongIds(chunk)
                    playEventDao.deleteBySongIds(chunk)
                    songDao.deleteByIds(chunk)
                }
            }
            DeleteSongsResult(deleted = deleted, failed = failed)
        }

    private fun deleteAudioFile(uriString: String): Boolean {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return try {
            val document = DocumentFile.fromSingleUri(context, uri)
            if (document == null || !document.exists()) return true
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.deleteDocument(context.contentResolver, uri) || document.delete()
            } else {
                document.delete()
            }
        } catch (e: FileNotFoundException) {
            // The file is already gone; drop the stale library row as well.
            true
        } catch (e: SecurityException) {
            false
        } catch (t: Throwable) {
            false
        }
    }

    override fun observePlaylists(): Flow<List<PlaylistInfo>> =
        playlistDao.observePlaylists().map { list -> list.map(PlaylistProjection::toModel) }

    override fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> =
        playlistDao.observeSongs(playlistId).map { it.map(SongEntity::toModel) }

    override suspend fun createPlaylist(name: String): Long =
        playlistDao.insert(PlaylistEntity(name = name, createdAt = System.currentTimeMillis()))

    override suspend fun renamePlaylist(id: Long, name: String) = playlistDao.rename(id, name)

    override suspend fun deletePlaylist(id: Long) = playlistDao.deletePlaylist(id)

    override suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) =
        playlistDao.addSongs(playlistId, songIds)

    override suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) =
        playlistDao.removeSong(playlistId, songId)

    override suspend fun reorderPlaylist(playlistId: Long, orderedSongIds: List<Long>) =
        playlistDao.reorder(playlistId, orderedSongIds)

    override fun observeQueue(): Flow<QueueSnapshot> =
        combine(queueDao.observeMeta(), queueDao.observeItems()) { meta, items ->
            QueueSnapshot(
                songIds = items.sortedBy { it.position }.map { it.songId },
                currentIndex = meta?.currentIndex ?: 0,
                shuffle = meta?.shuffle ?: false,
                repeatMode = meta?.repeatMode ?: 0,
                positionMs = meta?.positionMs ?: 0L,
            )
        }

    override suspend fun saveQueue(snapshot: QueueSnapshot) {
        val items = snapshot.songIds.mapIndexed { index, songId ->
            QueueItemEntity(queueId = 1, songId = songId, position = index)
        }
        val meta = QueueMetaEntity(
            id = 1,
            currentIndex = snapshot.currentIndex.coerceAtLeast(0),
            shuffle = snapshot.shuffle,
            repeatMode = snapshot.repeatMode,
            positionMs = snapshot.positionMs.coerceAtLeast(0L),
        )
        queueDao.replace(items, meta)
    }

    override fun observePlayEvents(): Flow<List<PlayEventModel>> =
        playEventDao.observeRecent(200).map { list -> list.map(PlayEventEntity::toModel) }

    override suspend fun logPlayEvent(songId: Long, type: String, completionRatio: Float) {
        playEventDao.insert(
            PlayEventEntity(
                songId = songId,
                type = type,
                timestamp = System.currentTimeMillis(),
                completionRatio = completionRatio.coerceIn(0f, 1f),
                hourOfDay = LocalTime.now().hour,
            ),
        )
    }

    override fun observeAudioFeatures(): Flow<List<AudioFeatureModel>> =
        audioFeatureDao.observeAll().map { list -> list.map(AudioFeatureEntity::toModel) }

    override suspend fun songsNeedingStyle(): List<Song> =
        songDao.songsNeedingStyle().map(SongEntity::toModel)

    override suspend fun saveAudioFeatures(features: List<AudioFeatureModel>) {
        if (features.isEmpty()) return
        features.chunked(200).forEach { chunk ->
            audioFeatureDao.upsertAll(chunk.map(AudioFeatureModel::toEntity))
        }
    }
}

private fun SongEntity.toModel() = Song(
    id = id,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumArtist = albumArtist,
    genre = genre,
    year = year,
    trackNumber = trackNumber,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    dateAdded = dateAdded,
    relativePath = relativePath,
    folderName = folderName,
    artPath = artPath,
    fingerprint = fingerprint,
    isPlayable = isPlayable,
    metadataSource = metadataSource,
    isHidden = isHidden,
)

private fun Song.toEntity() = SongEntity(
    id = id,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumArtist = albumArtist,
    genre = genre,
    year = year,
    trackNumber = trackNumber,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    dateAdded = dateAdded,
    relativePath = relativePath,
    folderName = folderName,
    artPath = artPath,
    fingerprint = fingerprint,
    isPlayable = isPlayable,
    metadataSource = metadataSource,
    isHidden = isHidden,
)

private fun GroupProjection.toModel() = GroupItem(
    key = key,
    displayName = displayName,
    songCount = songCount,
    artPath = artPath,
)

private fun PlaylistProjection.toModel() = PlaylistInfo(
    id = id,
    name = name,
    songCount = songCount,
    createdAt = createdAt,
)

private fun PlayEventEntity.toModel() = PlayEventModel(
    id = id,
    songId = songId,
    type = type,
    timestamp = timestamp,
    completionRatio = completionRatio,
    hourOfDay = hourOfDay,
)

private fun AudioFeatureEntity.toModel() = AudioFeatureModel(
    songId = songId,
    label = label,
    confidence = confidence,
    embedding = embedding,
    energy = energy,
    tempo = tempo,
)

private fun AudioFeatureModel.toEntity() = AudioFeatureEntity(
    songId = songId,
    label = label,
    confidence = confidence,
    embedding = embedding,
    energy = energy,
    tempo = tempo,
)
