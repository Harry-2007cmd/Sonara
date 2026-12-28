package dev.sonara.player.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.db.SonaraDatabase
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.prefs.AppPreferences
import dev.sonara.player.data.prefs.AppPrefs
import dev.sonara.player.data.repository.MusicRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoudnessProgress(val measured: Int = 0, val total: Int = 0)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val repository: MusicRepository,
    database: SonaraDatabase,
) : ViewModel() {
    val prefs: StateFlow<AppPrefs> = preferences.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPrefs())

    val hiddenSongs: StateFlow<List<Song>> = repository.observeHiddenSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val loudnessDao = database.loudnessDao()

    val loudnessProgress: StateFlow<LoudnessProgress> = combine(
        loudnessDao.observeMeasuredCount(),
        loudnessDao.observePlayableCount(),
    ) { measured, total -> LoudnessProgress(measured, total) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoudnessProgress())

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

    fun setEqEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setEqEnabled(enabled) }
    }

    fun setBassGainDb(db: Float) {
        viewModelScope.launch { preferences.setBassGainDb(db) }
    }

    fun setTrebleGainDb(db: Float) {
        viewModelScope.launch { preferences.setTrebleGainDb(db) }
    }

    fun setNormalizationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setNormalizationEnabled(enabled) }
    }

    fun unhideSongs(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch { repository.unhideSongs(songIds) }
    }
}
