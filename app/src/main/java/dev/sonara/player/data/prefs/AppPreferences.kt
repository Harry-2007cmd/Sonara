package dev.sonara.player.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sonaraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonara_prefs")

data class AppPrefs(
    val treeUris: Set<String> = emptySet(),
    val dynamicColor: Boolean = false,
    val aiEnabled: Boolean = false,
    val rerankWeights: Map<String, Float> = emptyMap(),
)

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val TREE_URIS = stringSetPreferencesKey("tree_uris")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val RERANK_WEIGHTS = stringPreferencesKey("rerank_weights")
    }

    val prefs: Flow<AppPrefs> = context.sonaraDataStore.data.map { p ->
        AppPrefs(
            treeUris = p[Keys.TREE_URIS] ?: emptySet(),
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            aiEnabled = p[Keys.AI_ENABLED] ?: false,
            rerankWeights = decodeWeights(p[Keys.RERANK_WEIGHTS]),
        )
    }

    suspend fun addTreeUri(uri: String) {
        context.sonaraDataStore.edit { p ->
            p[Keys.TREE_URIS] = (p[Keys.TREE_URIS] ?: emptySet()) + uri
        }
    }

    suspend fun removeTreeUri(uri: String) {
        context.sonaraDataStore.edit { p ->
            p[Keys.TREE_URIS] = (p[Keys.TREE_URIS] ?: emptySet()) - uri
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.sonaraDataStore.edit { p -> p[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.sonaraDataStore.edit { p -> p[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setWeight(key: String, value: Float) {
        context.sonaraDataStore.edit { p ->
            val current = decodeWeights(p[Keys.RERANK_WEIGHTS]).toMutableMap()
            current[key] = value.coerceIn(0f, 2f)
            p[Keys.RERANK_WEIGHTS] = encodeWeights(current)
        }
    }

    suspend fun adjustWeight(key: String, delta: Float) = adjustWeights(mapOf(key to delta))

    /** Applies several feedback deltas in one DataStore write, avoiding repeated UI recomputation. */
    suspend fun adjustWeights(deltas: Map<String, Float>) {
        if (deltas.isEmpty()) return
        context.sonaraDataStore.edit { p ->
            val current = decodeWeights(p[Keys.RERANK_WEIGHTS]).toMutableMap()
            deltas.forEach { (key, delta) ->
                val updated = (current[key] ?: DEFAULT_WEIGHTS[key] ?: 1f) + delta
                current[key] = updated.coerceIn(0.05f, 2f)
            }
            p[Keys.RERANK_WEIGHTS] = encodeWeights(current)
        }
    }

    private fun decodeWeights(raw: String?): Map<String, Float> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split('|').mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) parts[1].toFloatOrNull()?.let { parts[0] to it } else null
        }.toMap()
    }

    private fun encodeWeights(weights: Map<String, Float>): String =
        weights.entries.joinToString("|") { "${it.key}:${it.value}" }

    private companion object {
        val DEFAULT_WEIGHTS = mapOf(
            "similarity" to 1.0f,
            "style" to 0.8f,
            "popularity" to 0.4f,
            "freshness" to 0.2f,
            "discovery" to 0.15f,
        )
    }
}
