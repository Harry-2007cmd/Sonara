package dev.sonara.player.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceModelsTest {
    @Test
    fun `theme catalog ids are unique and default resolves`() {
        val ids = ThemeCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(ThemeCatalog.DEFAULT_THEME_ID, ThemeCatalog.find(null).id)
        assertEquals(ThemeCatalog.DEFAULT_THEME_ID, ThemeCatalog.find("does_not_exist").id)
        assertTrue(ThemeCatalog.all.any { it.glass })
        assertTrue(ThemeCatalog.all.any { it.dynamic })
        assertTrue(ThemeCatalog.all.all { it.label.isNotBlank() && it.description.isNotBlank() })
    }

    @Test
    fun `theme resolution honors legacy dynamic flag and explicit dynamic selection`() {
        assertEquals(ThemeCatalog.DYNAMIC_THEME_ID, ThemeCatalog.effectiveThemeId(null, true))
        assertEquals(ThemeCatalog.DYNAMIC_THEME_ID, ThemeCatalog.effectiveThemeId(ThemeCatalog.DYNAMIC_THEME_ID, false))
        assertEquals(ThemeCatalog.FROST_GLASS_ID, ThemeCatalog.effectiveThemeId(ThemeCatalog.FROST_GLASS_ID, false))
        assertEquals(ThemeCatalog.DEFAULT_THEME_ID, ThemeCatalog.effectiveThemeId("unknown", false))
    }

    @Test
    fun `every theme palette meets readable text contrast in light and dark`() {
        val pairs: List<Pair<String, (PaletteSpec) -> Pair<Long, Long>>> = listOf(
            "onBackground/background" to { it.onBackground to it.background },
            "onSurface/surface" to { it.onSurface to it.surface },
            "onPrimary/primary" to { it.onPrimary to it.primary },
            "onPrimaryContainer/primaryContainer" to { it.onPrimaryContainer to it.primaryContainer },
            "onSecondary/secondary" to { it.onSecondary to it.secondary },
            "onSecondaryContainer/secondaryContainer" to { it.onSecondaryContainer to it.secondaryContainer },
            "onTertiary/tertiary" to { it.onTertiary to it.tertiary },
            "onTertiaryContainer/tertiaryContainer" to { it.onTertiaryContainer to it.tertiaryContainer },
            "onSurfaceVariant/surfaceVariant" to { it.onSurfaceVariant to it.surfaceVariant },
            "onError/error" to { it.onError to it.error },
            "onErrorContainer/errorContainer" to { it.onErrorContainer to it.errorContainer },
            "inverseOnSurface/inverseSurface" to { it.inverseOnSurface to it.inverseSurface },
        )
        for (spec in ThemeCatalog.all) {
            for ((mode, palette) in listOf("light" to spec.light, "dark" to spec.dark)) {
                for ((name, pair) in pairs) {
                    val (foreground, background) = pair(palette)
                    val contrast = ColorMath.contrastRatio(foreground, background)
                    assertTrue(
                        "${spec.id} $mode $name contrast too low: $contrast",
                        contrast >= 4.5,
                    )
                }
            }
        }
    }

    @Test
    fun `scrim keeps text readable over black or white worst case wallpaper`() {
        for (spec in ThemeCatalog.all) {
            for ((mode, palette) in listOf("light" to spec.light, "dark" to spec.dark)) {
                for (wallpaper in listOf(0xFF000000, 0xFFFFFFFF)) {
                    val scrimmed = ColorMath.composite(palette.background, spec.scrimAlpha, wallpaper)
                    val contrast = ColorMath.contrastRatio(palette.onBackground, scrimmed)
                    assertTrue(
                        "${spec.id} $mode scrim contrast too low over ${wallpaper.toString(16)}: $contrast",
                        contrast >= 4.5,
                    )
                }
            }
        }
    }

    @Test
    fun `glass themes use translucency while standard themes stay opaque`() {
        assertEquals(1f, ThemeCatalog.surfaceAlpha(ThemeCatalog.find("terracotta")), 0f)
        assertTrue(ThemeCatalog.surfaceAlpha(ThemeCatalog.find(ThemeCatalog.FROST_GLASS_ID)) < 1f)
        assertTrue(ThemeCatalog.surfaceAlpha(ThemeCatalog.find(ThemeCatalog.MIDNIGHT_GLASS_ID)) < 1f)
        assertTrue(ThemeCatalog.find(ThemeCatalog.FROST_GLASS_ID).scrimAlpha < 1f)
    }

    @Test
    fun `notification accent follows theme and mode`() {
        val light = ThemeCatalog.find("terracotta").light.primary
        val dark = ThemeCatalog.find("terracotta").dark.primary
        assertEquals(light, ThemeCatalog.notificationAccent("terracotta", false, dark = false))
        assertEquals(dark, ThemeCatalog.notificationAccent("terracotta", false, dark = true))
        assertEquals(
            ThemeCatalog.find(ThemeCatalog.FROST_GLASS_ID).light.primary,
            ThemeCatalog.notificationAccent(ThemeCatalog.FROST_GLASS_ID, false, dark = false),
        )
        assertEquals(light, ThemeCatalog.notificationAccent("dynamic", true, dark = false))
    }

    @Test
    fun `wallpaper catalog has all kinds and unique ids`() {
        val ids = WallpaperCatalog.preinstalled.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(WallpaperCatalog.DEFAULT_ID, WallpaperCatalog.resolveSelection("missing", false, false))
        assertEquals(WallpaperCatalog.NONE_ID, WallpaperCatalog.DEFAULT_ID)
        assertTrue(WallpaperCatalog.preinstalledFor(WallpaperKind.STATIC).size >= 3)
        assertTrue(WallpaperCatalog.preinstalledFor(WallpaperKind.LIVE).isNotEmpty())
        assertEquals(7, WallpaperCatalog.preinstalledFor(WallpaperKind.THREE_D).size)
        assertTrue(WallpaperCatalog.preinstalledFor(WallpaperKind.THREE_D).all { it.title.isNotBlank() && it.description.isNotBlank() })
        assertNotNull(WallpaperCatalog.find(WallpaperCatalog.CUSTOM_STATIC_ID))
        assertNotNull(WallpaperCatalog.find(WallpaperCatalog.CUSTOM_LIVE_ID))
        assertTrue(WallpaperCatalog.preinstalled.all { it.preinstalled })
        assertFalse(WallpaperCatalog.find(WallpaperCatalog.CUSTOM_STATIC_ID)!!.preinstalled)
    }

    @Test
    fun `custom selection falls back when its file is missing`() {
        assertEquals(WallpaperCatalog.CUSTOM_STATIC_ID, WallpaperCatalog.resolveSelection(WallpaperCatalog.CUSTOM_STATIC_ID, true, false))
        assertEquals(WallpaperCatalog.CUSTOM_LIVE_ID, WallpaperCatalog.resolveSelection(WallpaperCatalog.CUSTOM_LIVE_ID, false, true))
        assertEquals(WallpaperCatalog.DEFAULT_ID, WallpaperCatalog.resolveSelection(WallpaperCatalog.CUSTOM_STATIC_ID, false, true))
        assertEquals(WallpaperCatalog.DEFAULT_ID, WallpaperCatalog.resolveSelection(WallpaperCatalog.CUSTOM_LIVE_ID, true, false))
    }

    @Test
    fun `appearance resolver returns effective theme and wallpaper`() {
        val state = AppearanceResolver.resolve(
            themeId = ThemeCatalog.MIDNIGHT_GLASS_ID,
            dynamicColor = false,
            selectedWallpaperId = WallpaperCatalog.CUSTOM_LIVE_ID,
            hasCustomStatic = false,
            hasCustomLive = false,
            customStaticPath = null,
            customLivePath = "/tmp/missing.mp4",
        )
        assertEquals(ThemeCatalog.MIDNIGHT_GLASS_ID, state.themeId)
        assertFalse(state.dynamicColor)
        assertEquals(WallpaperCatalog.DEFAULT_ID, state.effectiveWallpaperId)
        assertEquals(WallpaperCatalog.DEFAULT_ID, state.wallpaper.id)
        assertEquals(WallpaperCatalog.CUSTOM_LIVE_ID, state.selectedWallpaperId)

        val dynamic = AppearanceResolver.resolve(
            themeId = ThemeCatalog.FROST_GLASS_ID,
            dynamicColor = true,
            selectedWallpaperId = WallpaperCatalog.STATIC_FROST_ID,
            hasCustomStatic = false,
            hasCustomLive = false,
        )
        assertEquals(ThemeCatalog.DYNAMIC_THEME_ID, dynamic.themeId)
        assertTrue(dynamic.dynamicColor)
        assertEquals(WallpaperCatalog.STATIC_FROST_ID, dynamic.effectiveWallpaperId)
        assertTrue(dynamic.wallpaperActive)
        assertFalse(state.wallpaperActive)

        val default = AppearanceResolver.resolve(
            themeId = null,
            dynamicColor = false,
            selectedWallpaperId = null,
            hasCustomStatic = false,
            hasCustomLive = false,
        )
        assertEquals(WallpaperCatalog.NONE_ID, default.effectiveWallpaperId)
        assertFalse(default.wallpaperActive)
    }
}
