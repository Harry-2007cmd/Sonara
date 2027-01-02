package dev.sonara.player.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.sonara.player.appearance.ThemeCatalog
import dev.sonara.player.appearance.WallpaperCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sonaraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonara_prefs")

data class AppPrefs(
    val treeUris: Set<String> = emptySet(),
    val dynamicColor: Boolean = false,
    val themeId: String = ThemeCatalog.DEFAULT_THEME_ID,
    val wallpaperId: String = WallpaperCatalog.DEFAULT_ID,
    val aiEnabled: Boolean = false,
    val rerankWeights: Map<String, Float> = emptyMap(),
    val eqEnabled: Boolean = true,
    val bassGainDb: Float = 2f,
    val trebleGainDb: Float = 1.5f,
    val normalizationEnabled: Boolean = true,
    val userName: String = "",
    val preferredStyles: Set<String> = emptySet(),
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val MAX_NAME_LENGTH = 40

        fun normalizeName(value: String): String = value.trim().take(MAX_NAME_LENGTH)

        fun normalizeStyles(styles: Set<String>): Set<String> =
            styles.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val TREE_URIS = stringSetPreferencesKey("tree_uris")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val THEME_ID = stringPreferencesKey("theme_id")
        val WALLPAPER_ID = stringPreferencesKey("wallpaper_id")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val RERANK_WEIGHTS = stringPreferencesKey("rerank_weights")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val BASS_GAIN_DB = floatPreferencesKey("bass_gain_db")
        val TREBLE_GAIN_DB = floatPreferencesKey("treble_gain_db")
        val NORMALIZATION_ENABLED = booleanPreferencesKey("normalization_enabled")
        val USER_NAME = stringPreferencesKey("user_name")
        val PREFERRED_STYLES = stringSetPreferencesKey("preferred_styles")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val prefs: Flow<AppPrefs> = context.sonaraDataStore.data.map { p ->
        AppPrefs(
            treeUris = p[Keys.TREE_URIS] ?: emptySet(),
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            themeId = p[Keys.THEME_ID] ?: ThemeCatalog.DEFAULT_THEME_ID,
            wallpaperId = p[Keys.WALLPAPER_ID] ?: WallpaperCatalog.DEFAULT_ID,
            aiEnabled = p[Keys.AI_ENABLED] ?: false,
            rerankWeights = decodeWeights(p[Keys.RERANK_WEIGHTS]),
            eqEnabled = p[Keys.EQ_ENABLED] ?: true,
            bassGainDb = p[Keys.BASS_GAIN_DB] ?: 2f,
            trebleGainDb = p[Keys.TREBLE_GAIN_DB] ?: 1.5f,
            normalizationEnabled = p[Keys.NORMALIZATION_ENABLED] ?: true,
            userName = AppPrefs.normalizeName(p[Keys.USER_NAME] ?: ""),
            preferredStyles = AppPrefs.normalizeStyles(p[Keys.PREFERRED_STYLES] ?: emptySet()),
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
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
        context.sonaraDataStore.edit { p ->
            p[Keys.DYNAMIC_COLOR] = enabled
            p[Keys.THEME_ID] = if (enabled) ThemeCatalog.DYNAMIC_THEME_ID else ThemeCatalog.DEFAULT_THEME_ID
        }
    }

    /** Stores the theme and legacy dynamic-color flag in one write so the UI never sees a half state. */
    suspend fun setThemeSelection(themeId: String, dynamicColor: Boolean) {
        context.sonaraDataStore.edit { p ->
            p[Keys.THEME_ID] = themeId
            p[Keys.DYNAMIC_COLOR] = dynamicColor
        }
    }

    suspend fun setWallpaperId(wallpaperId: String) {
        context.sonaraDataStore.edit { p -> p[Keys.WALLPAPER_ID] = wallpaperId }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.sonaraDataStore.edit { p -> p[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.sonaraDataStore.edit { p -> p[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setBassGainDb(db: Float) {
        context.sonaraDataStore.edit { p -> p[Keys.BASS_GAIN_DB] = db.coerceIn(-6f, 6f) }
    }

    suspend fun setTrebleGainDb(db: Float) {
        context.sonaraDataStore.edit { p -> p[Keys.TREBLE_GAIN_DB] = db.coerceIn(-6f, 6f) }
    }

    suspend fun setNormalizationEnabled(enabled: Boolean) {
        context.sonaraDataStore.edit { p -> p[Keys.NORMALIZATION_ENABLED] = enabled }
    }

    suspend fun setUserName(name: String) {
        context.sonaraDataStore.edit { p -> p[Keys.USER_NAME] = AppPrefs.normalizeName(name) }
    }

    suspend fun setPreferredStyles(styles: Set<String>) {
        context.sonaraDataStore.edit { p -> p[Keys.PREFERRED_STYLES] = AppPrefs.normalizeStyles(styles) }
    }

    suspend fun completeOnboarding(
        userName: String,
        preferredStyles: Set<String>,
        eqEnabled: Boolean,
        normalizationEnabled: Boolean,
        aiEnabled: Boolean,
    ) {
        context.sonaraDataStore.edit { p ->
            p[Keys.USER_NAME] = AppPrefs.normalizeName(userName)
            p[Keys.PREFERRED_STYLES] = AppPrefs.normalizeStyles(preferredStyles)
            p[Keys.EQ_ENABLED] = eqEnabled
            p[Keys.NORMALIZATION_ENABLED] = normalizationEnabled
            p[Keys.AI_ENABLED] = aiEnabled
            p[Keys.ONBOARDING_COMPLETED] = true
        }
    }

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
