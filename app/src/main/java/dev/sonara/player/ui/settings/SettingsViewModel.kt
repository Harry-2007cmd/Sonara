package dev.sonara.player.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.appearance.AppearanceSettings
import dev.sonara.player.appearance.AppearanceState
import dev.sonara.player.appearance.WallpaperKind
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
    private val appearanceSettings: AppearanceSettings,
) : ViewModel() {
    val prefs: StateFlow<AppPrefs> = preferences.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPrefs())

    val appearance: StateFlow<AppearanceState> = appearanceSettings.state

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

    fun selectTheme(themeId: String) {
        viewModelScope.launch { runCatching { appearanceSettings.selectTheme(themeId) } }
    }

    fun selectWallpaper(wallpaperId: String) {
        viewModelScope.launch { runCatching { appearanceSettings.selectWallpaper(wallpaperId) } }
    }

    fun importCustomWallpaper(kind: WallpaperKind, uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val message = runCatching {
                when (kind) {
                    WallpaperKind.STATIC -> appearanceSettings.importCustomStatic(uri)
                    WallpaperKind.LIVE -> appearanceSettings.importCustomLive(uri)
                    WallpaperKind.THREE_D -> error("Custom 3D wallpapers are not supported")
                }
            }.fold(
                onSuccess = {
                    when (kind) {
                        WallpaperKind.STATIC -> "Custom image set as wallpaper"
                        WallpaperKind.LIVE -> "Custom video set as wallpaper"
                        WallpaperKind.THREE_D -> "Wallpaper updated"
                    }
                },
                onFailure = { error -> error.message ?: "Could not import wallpaper" },
            )
            onResult(message)
        }
    }

    fun removeCustomWallpaper(kind: WallpaperKind, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { appearanceSettings.removeCustom(kind) }
            onResult(
                result.fold(
                    onSuccess = {
                        when (kind) {
                            WallpaperKind.STATIC -> "Custom image removed"
                            WallpaperKind.LIVE -> "Custom video removed"
                            WallpaperKind.THREE_D -> "Nothing removed"
                        }
                    },
                    onFailure = { error -> error.message ?: "Could not remove wallpaper" },
                ),
            )
        }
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

    fun setUserName(name: String) {
        viewModelScope.launch { preferences.setUserName(name) }
    }

    fun setPreferredStyles(styles: Set<String>) {
        viewModelScope.launch { preferences.setPreferredStyles(styles) }
    }

    fun unhideSongs(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch { repository.unhideSongs(songIds) }
    }
}
