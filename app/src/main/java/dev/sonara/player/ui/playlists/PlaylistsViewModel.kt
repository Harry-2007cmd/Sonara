package dev.sonara.player.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.model.PlaylistInfo
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.repository.MusicRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val repository: MusicRepository,
) : ViewModel() {
    val playlists: StateFlow<List<PlaylistInfo>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun playlistSongs(playlistId: Long): StateFlow<List<Song>> =
        repository.observePlaylistSongs(playlistId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.createPlaylist(trimmed) }
    }

    fun rename(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.renamePlaylist(id, trimmed) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deletePlaylist(id) }
    }

    fun removeSong(playlistId: Long, songId: Long) {
        viewModelScope.launch { repository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun saveQueueAsPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val queue = repository.observeQueue().first()
            if (queue.explicitSongIds.isEmpty()) return@launch
            val songs = repository.getSongs(queue.explicitSongIds).filter { it.isPlayable && !it.isHidden }
            val byId = songs.associateBy { it.id }
            val orderedIds = queue.explicitSongIds.mapNotNull { byId[it]?.id }
            if (orderedIds.isEmpty()) return@launch
            val id = repository.createPlaylist(trimmed)
            repository.addSongsToPlaylist(id, orderedIds)
        }
    }
}
