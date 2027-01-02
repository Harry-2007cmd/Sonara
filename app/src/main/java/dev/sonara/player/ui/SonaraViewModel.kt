package dev.sonara.player.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.model.PlayerUiState
import dev.sonara.player.data.model.PlaylistInfo
import dev.sonara.player.data.lyrics.Lyrics
import dev.sonara.player.data.lyrics.LyricsRepository
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.repository.MusicRepository
import dev.sonara.player.playback.PlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LyricsUiState(
    val songId: Long? = null,
    val loading: Boolean = false,
    val lyrics: Lyrics? = null,
)

@HiltViewModel
class SonaraViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val player: PlayerController,
    private val lyricsRepository: LyricsRepository,
) : ViewModel() {
    val playerState: StateFlow<PlayerUiState> = player.state

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()

    val playlists: StateFlow<List<PlaylistInfo>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        player.connect()
        viewModelScope.launch {
            player.state
                .map { it.currentSong }
                .distinctUntilChanged { old, new -> old?.id == new?.id && old?.uri == new?.uri }
                .collectLatest { song ->
                    if (song == null) {
                        _lyrics.value = LyricsUiState()
                    } else {
                        _lyrics.value = LyricsUiState(songId = song.id, loading = true)
                        val loaded = lyricsRepository.load(song)
                        _lyrics.value = LyricsUiState(songId = song.id, loading = false, lyrics = loaded)
                    }
                }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) {
            _snackbarMessage.value = "No playable songs available"
            return
        }
        player.playSongs(songs, startIndex)
    }

    fun shuffleAll() {
        viewModelScope.launch {
            val songs = repository.allPlayableSongs()
            if (songs.isEmpty()) {
                _snackbarMessage.value = "Import a music folder to start listening"
            } else {
                player.shufflePlay(songs)
            }
        }
    }

    fun addToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        player.addToQueue(songs)
        _snackbarMessage.value = if (songs.size == 1) "Added to queue" else "Added ${songs.size} songs to queue"
    }

    fun playNext(songs: List<Song>) {
        if (songs.isEmpty()) return
        player.playNext(songs)
        _snackbarMessage.value = if (songs.size == 1) "Playing next" else "Will play ${songs.size} songs next"
    }

    fun createPlaylist(name: String, songIds: List<Long> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(trimmed)
            if (songIds.isNotEmpty()) repository.addSongsToPlaylist(id, songIds)
            _snackbarMessage.value = "Playlist created"
        }
    }

    fun playStyle(style: String) {
        viewModelScope.launch {
            val songs = repository.songsOfStyle(style).first().filter { it.isPlayable }
            if (songs.isNotEmpty()) player.playSongs(songs) else _snackbarMessage.value = "No songs for $style"
        }
    }

    fun addStyleToQueue(style: String) {
        viewModelScope.launch {
            val songs = repository.songsOfStyle(style).first().filter { it.isPlayable }
            if (songs.isNotEmpty()) player.addToQueue(songs)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch {
            repository.addSongsToPlaylist(playlistId, songIds)
            _snackbarMessage.value = "Added to playlist"
        }
    }

    fun hideSongs(songs: List<Song>) {
        val ids = songs.map { it.id }.distinct()
        if (ids.isEmpty()) return
        player.removeSongsByIds(ids.toSet())
        viewModelScope.launch {
            repository.hideSongs(ids)
            _snackbarMessage.value = if (ids.size == 1) {
                "Song hidden, restore it in Settings > Hidden songs"
            } else {
                "${ids.size} songs hidden, restore them in Settings > Hidden songs"
            }
        }
    }

    fun deleteSongsPermanently(songs: List<Song>) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            val result = repository.deleteSongsPermanently(songs)
            // Only drop songs from the queue once their files are really gone.
            player.removeSongsByIds(result.deletedIds.toSet())
            _snackbarMessage.value = when {
                result.failed == 0 && result.deleted > 0 ->
                    if (result.deleted == 1) "Song deleted permanently" else "${result.deleted} songs deleted permanently"
                result.deleted == 0 ->
                    "Couldn't delete ${if (songs.size == 1) "the song" else "the songs"}, re-import the folder in Settings to grant write access"
                else ->
                    "Deleted ${result.deleted}, ${result.failed} could not be deleted, re-import the folder in Settings to grant write access"
            }
        }
    }

    fun removeFromQueue(index: Int) = player.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = player.moveQueueItem(from, to)
    fun clearQueue() = player.clearQueue()
    fun togglePlayPause() = player.togglePlayPause()
    fun play() = player.play()
    fun pause() = player.pause()
    fun skipNext() = player.skipNext()
    fun skipPrevious() = player.skipPrevious()
    fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    fun setShuffle(enabled: Boolean) = player.setShuffle(enabled)
    fun cycleRepeatMode() = player.cycleRepeatMode()
    fun reportCurrentUnplayable() = player.reportCurrentUnplayable()

    override fun onCleared() {
        player.disconnect()
        super.onCleared()
    }
}
