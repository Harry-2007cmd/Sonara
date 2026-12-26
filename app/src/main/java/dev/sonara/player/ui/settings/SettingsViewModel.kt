package dev.sonara.player.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.prefs.AppPreferences
import dev.sonara.player.data.prefs.AppPrefs
import dev.sonara.player.data.repository.MusicRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val repository: MusicRepository,
) : ViewModel() {
    val prefs: StateFlow<AppPrefs> = preferences.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPrefs())

    val hiddenSongs: StateFlow<List<Song>> = repository.observeHiddenSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addTreeUri(uri: String) {
        viewModelScope.launch { preferences.addTreeUri(uri) }
    }

    fun removeTreeUri(uri: String) {
        viewModelScope.launch { preferences.removeTreeUri(uri) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicColor(enabled) }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAiEnabled(enabled) }
    }

    fun unhideSongs(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch { repository.unhideSongs(songIds) }
    }
}
