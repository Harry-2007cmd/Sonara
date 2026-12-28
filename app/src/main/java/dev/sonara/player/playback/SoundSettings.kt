package dev.sonara.player.playback

import dev.sonara.player.audio.TrackLoudness
import dev.sonara.player.data.db.SonaraDatabase
import dev.sonara.player.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

data class SoundState(
    val eqEnabled: Boolean = true,
    val bassDb: Float = 2f,
    val trebleDb: Float = 1.5f,
    val normalizationEnabled: Boolean = true,
    val gains: Map<Long, TrackLoudness> = emptyMap(),
)

/** Merges persisted sound preferences with measured track loudness for playback and UI. */
@Singleton
class SoundSettings @Inject constructor(
    preferences: AppPreferences,
    database: SonaraDatabase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val state: StateFlow<SoundState> = combine(
        preferences.prefs,
        database.loudnessDao().observeAll(),
    ) { prefs, rows ->
        SoundState(
            eqEnabled = prefs.eqEnabled,
            bassDb = prefs.bassGainDb,
            trebleDb = prefs.trebleGainDb,
            normalizationEnabled = prefs.normalizationEnabled,
            gains = rows.associate { it.songId to TrackLoudness(it.gainDb, it.peakDb) },
        )
    }.stateIn(scope, SharingStarted.Eagerly, SoundState())
}
