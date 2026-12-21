package dev.sonara.player.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.model.GroupItem
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.repository.MusicRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class SongSort { TITLE, ARTIST, RECENTLY_ADDED }
enum class LibraryTab(val label: String) { SONGS("Songs"), ARTISTS("Artists"), ALBUMS("Albums"), GENRES("Genres & Styles"), FOLDERS("Folders") }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MusicRepository,
) : ViewModel() {
    val query = MutableStateFlow("")
    val sort = MutableStateFlow(SongSort.TITLE)
    val selectedTab = MutableStateFlow(LibraryTab.SONGS)

    val songs: StateFlow<List<Song>> = combine(query, sort) { q, s -> q to s }
        .flatMapLatest { (q, s) ->
            val source = if (q.isBlank()) repository.observeSongs() else repository.searchSongs(q)
            combine(source, MutableStateFlow(s)) { list, sortMode -> sortSongs(list, sortMode) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<GroupItem>> = repository.observeArtists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val albums: StateFlow<List<GroupItem>> = repository.observeAlbums()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val styles: StateFlow<List<GroupItem>> = repository.observeStyles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val folders: StateFlow<List<GroupItem>> = repository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun songsFor(tab: LibraryTab, key: String): StateFlow<List<Song>> = when (tab) {
        LibraryTab.ARTISTS -> repository.songsOfArtist(key)
        LibraryTab.ALBUMS -> repository.songsOfAlbum(key)
        LibraryTab.GENRES -> repository.songsOfStyle(key)
        LibraryTab.FOLDERS -> repository.songsOfFolder(key)
        LibraryTab.SONGS -> repository.observeSongs()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun sortSongs(songs: List<Song>, sort: SongSort): List<Song> = when (sort) {
        SongSort.TITLE -> songs.sortedBy { it.title.lowercase() }
        SongSort.ARTIST -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.trackNumber ?: Int.MAX_VALUE }, { it.title.lowercase() }))
        SongSort.RECENTLY_ADDED -> songs.sortedByDescending { it.dateAdded }
    }
}
