package dev.sonara.player.data.recommendation

import dev.sonara.player.data.prefs.AppPreferences
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Tiny online update: listening feedback nudges the local re-ranking weights in DataStore. */
@Singleton
class RankingTrainer @Inject constructor(
    private val preferences: AppPreferences,
) {
    suspend fun record(type: String) {
        if (!preferences.prefs.first().aiEnabled) return
        val deltas = when (type) {
            "complete" -> mapOf(
                "similarity" to 0.01f,
                "style" to 0.008f,
                "popularity" to 0.004f,
            )
            "skip" -> mapOf(
                "similarity" to -0.02f,
                "discovery" to 0.01f,
            )
            "play" -> mapOf("freshness" to 0.004f)
            else -> return
        }
        preferences.adjustWeights(deltas)
    }
}
