package dev.sonara.player.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.prefs.AppPreferences
import dev.sonara.player.data.recommendation.OnDeviceRecommender
import dev.sonara.player.data.repository.MusicRepository
import dev.sonara.player.playback.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val preferences: AppPreferences,
    private val recommender: OnDeviceRecommender,
    private val player: PlayerController,
) : ViewModel() {
    val recentSongs: StateFlow<List<Song>> = repository.observeRecentSongs(12)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val songCount: StateFlow<Int> = repository.observeSongCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val userName: StateFlow<String> = preferences.prefs
        .map { it.userName }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val recommendations: StateFlow<OnDeviceRecommender.Sections> = combine(
        repository.observeSongs(),
        repository.observePlayEvents(),
        repository.observeAudioFeatures(),
        preferences.prefs,
    ) { songs, events, features, prefs ->
        recommender.rank(songs, events, features, prefs)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            OnDeviceRecommender.Sections(),
        )

    fun playStyle(style: String) {
        viewModelScope.launch {
            val songs = repositorySongsOfStyle(style)
            if (songs.isNotEmpty()) player.playSongs(songs)
        }
    }

    fun addStyleToQueue(style: String) {
        viewModelScope.launch {
            val songs = repositorySongsOfStyle(style)
            if (songs.isNotEmpty()) player.addToQueue(songs)
        }
    }

    private suspend fun repositorySongsOfStyle(style: String): List<Song> =
        repository.songsOfStyle(style).first().filter { it.isPlayable }
}
