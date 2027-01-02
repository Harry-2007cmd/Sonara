package dev.sonara.player.appearance

import android.net.Uri
import dev.sonara.player.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for the selected theme and wallpaper. Eager collection keeps the
 * playback notification in sync even when no UI is subscribed.
 */
@Singleton
class AppearanceSettings @Inject constructor(
    private val preferences: AppPreferences,
    private val store: WallpaperStore,
) {
    private val revision = MutableStateFlow(0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val state: StateFlow<AppearanceState> = combine(preferences.prefs, revision) { prefs, _ ->
        resolveState(prefs.themeId, prefs.dynamicColor, prefs.wallpaperId)
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = resolveState(ThemeCatalog.DEFAULT_THEME_ID, false, WallpaperCatalog.DEFAULT_ID),
    )

    private fun resolveState(themeId: String, dynamicColor: Boolean, wallpaperId: String): AppearanceState {
        val staticFile = store.staticFile()
        val liveFile = store.liveFile()
        return AppearanceResolver.resolve(
            themeId = themeId,
            dynamicColor = dynamicColor,
            selectedWallpaperId = wallpaperId,
            hasCustomStatic = staticFile != null,
            hasCustomLive = liveFile != null,
            customStaticPath = staticFile?.absolutePath,
            customLivePath = liveFile?.absolutePath,
            customStaticVersion = staticFile?.let { it.lastModified() * 31L + it.length() } ?: 0L,
            customLiveVersion = liveFile?.let { it.lastModified() * 31L + it.length() } ?: 0L,
        )
    }

    suspend fun selectTheme(themeId: String) {
        val spec = ThemeCatalog.find(themeId)
        preferences.setThemeSelection(spec.id, spec.dynamic)
    }

    suspend fun selectWallpaper(wallpaperId: String) {
        val candidate = WallpaperCatalog.find(wallpaperId)?.id ?: WallpaperCatalog.DEFAULT_ID
        val safe = WallpaperCatalog.resolveSelection(candidate, store.hasStatic(), store.hasLive())
        preferences.setWallpaperId(safe)
    }

    suspend fun importCustomStatic(uri: Uri) {
        store.importStatic(uri)
        preferences.setWallpaperId(WallpaperCatalog.CUSTOM_STATIC_ID)
        revision.value += 1
    }

    suspend fun importCustomLive(uri: Uri) {
        store.importLive(uri)
        preferences.setWallpaperId(WallpaperCatalog.CUSTOM_LIVE_ID)
        revision.value += 1
    }

    suspend fun removeCustom(kind: WallpaperKind) {
        val current = state.value.selectedWallpaperId
        val selectedCustomId = when (kind) {
            WallpaperKind.STATIC -> WallpaperCatalog.CUSTOM_STATIC_ID
            WallpaperKind.LIVE -> WallpaperCatalog.CUSTOM_LIVE_ID
            WallpaperKind.THREE_D -> null
        }
        if (selectedCustomId != null && current == selectedCustomId) {
            preferences.setWallpaperId(WallpaperCatalog.DEFAULT_ID)
        }
        store.remove(kind)
        revision.value += 1
    }
}
