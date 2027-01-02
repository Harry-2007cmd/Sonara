package dev.sonara.player.appearance

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class WallpaperKind { STATIC, LIVE, THREE_D }

data class WallpaperOption(
    val id: String,
    val kind: WallpaperKind,
    val title: String,
    val description: String,
    val preinstalled: Boolean,
)

object WallpaperCatalog {
    const val NONE_ID = "none"
    const val DEFAULT_ID = NONE_ID
    const val CUSTOM_STATIC_ID = "custom_static"
    const val CUSTOM_LIVE_ID = "custom_live"
    const val STATIC_TERRACOTTA_ID = "static_terracotta"
    const val STATIC_FROST_ID = "static_frost"
    const val STATIC_MIDNIGHT_ID = "static_midnight"
    const val STATIC_AURORA_ID = "static_aurora"
    const val LIVE_AURORA_ID = "live_aurora"
    const val LIVE_EMBERS_ID = "live_embers"
    const val THREE_D_ORB_ID = "three_d_orb"
    const val THREE_D_PRISM_ID = "three_d_prism"
    const val THREE_D_BUBBLES_ID = "three_d_bubbles"
    const val THREE_D_IRIDESCENT_ID = "three_d_iridescent"
    const val THREE_D_CAPSULES_ID = "three_d_capsules"
    const val THREE_D_NEON_ID = "three_d_neon"
    const val THREE_D_CRYSTALS_ID = "three_d_crystals"

    val preinstalled: List<WallpaperOption> = listOf(
        WallpaperOption(NONE_ID, WallpaperKind.STATIC, "Theme background", "Use the theme color only", true),
        WallpaperOption(STATIC_TERRACOTTA_ID, WallpaperKind.STATIC, "Terracotta Mist", "Warm layered glow", true),
        WallpaperOption(STATIC_FROST_ID, WallpaperKind.STATIC, "Frost Dusk", "Cool silver and blue haze", true),
        WallpaperOption(STATIC_MIDNIGHT_ID, WallpaperKind.STATIC, "Midnight Veil", "Deep navy with violet light", true),
        WallpaperOption(STATIC_AURORA_ID, WallpaperKind.STATIC, "Aurora Drift", "Teal and violet ribbons", true),
        WallpaperOption(LIVE_AURORA_ID, WallpaperKind.LIVE, "Aurora Flow", "Slow drifting aurora", true),
        WallpaperOption(LIVE_EMBERS_ID, WallpaperKind.LIVE, "Ember Bokeh", "Soft floating ember light", true),
        WallpaperOption(THREE_D_ORB_ID, WallpaperKind.THREE_D, "Glass Orb", "Interactive 3D glass sphere", true),
        WallpaperOption(THREE_D_PRISM_ID, WallpaperKind.THREE_D, "Crystal Prism", "Rotating 3D prism", true),
        WallpaperOption(THREE_D_BUBBLES_ID, WallpaperKind.THREE_D, "Bubble Drift", "Slow drifting translucent bubbles", true),
        WallpaperOption(THREE_D_IRIDESCENT_ID, WallpaperKind.THREE_D, "Iridescent Orbs", "Large orbs with shifting rainbow rims", true),
        WallpaperOption(THREE_D_CAPSULES_ID, WallpaperKind.THREE_D, "Holo Capsules", "Floating holographic capsules", true),
        WallpaperOption(THREE_D_NEON_ID, WallpaperKind.THREE_D, "Neon Orbs", "Glowing neon spheres on deep violet", true),
        WallpaperOption(THREE_D_CRYSTALS_ID, WallpaperKind.THREE_D, "Floating Crystals", "Tumbling faceted crystals", true),
    )

    private val customStatic = WallpaperOption(
        CUSTOM_STATIC_ID,
        WallpaperKind.STATIC,
        "Custom image",
        "Your own photo, stored privately on this device",
        false,
    )

    private val customLive = WallpaperOption(
        CUSTOM_LIVE_ID,
        WallpaperKind.LIVE,
        "Custom video",
        "Your own muted looping video, stored privately on this device",
        false,
    )

    val byId: Map<String, WallpaperOption> = (preinstalled + listOf(customStatic, customLive)).associateBy { it.id }

    fun find(id: String?): WallpaperOption? = id?.let { byId[it] }

    fun preinstalledFor(kind: WallpaperKind): List<WallpaperOption> = preinstalled.filter { it.kind == kind }

    fun customFor(kind: WallpaperKind): WallpaperOption? = when (kind) {
        WallpaperKind.STATIC -> customStatic
        WallpaperKind.LIVE -> customLive
        WallpaperKind.THREE_D -> null
    }

    /**
     * Falls back to [DEFAULT_ID] when the stored selection is unknown or points at a custom media
     * slot that no longer has an imported file.
     */
    fun resolveSelection(id: String?, hasCustomStatic: Boolean, hasCustomLive: Boolean): String {
        val option = find(id) ?: return DEFAULT_ID
        return when (option.id) {
            CUSTOM_STATIC_ID -> if (hasCustomStatic) option.id else DEFAULT_ID
            CUSTOM_LIVE_ID -> if (hasCustomLive) option.id else DEFAULT_ID
            else -> option.id
        }
    }
}

/** Pure color helpers used by theme palettes and tests. */
object ColorMath {
    fun red(argb: Long): Int = ((argb shr 16) and 0xFF).toInt()
    fun green(argb: Long): Int = ((argb shr 8) and 0xFF).toInt()
    fun blue(argb: Long): Int = (argb and 0xFF).toInt()
    fun alpha(argb: Long): Int = ((argb shr 24) and 0xFF).toInt()

    fun argb(alpha: Int, red: Int, green: Int, blue: Int): Long =
        (alpha.coerceIn(0, 255).toLong() shl 24) or
            (red.coerceIn(0, 255).toLong() shl 16) or
            (green.coerceIn(0, 255).toLong() shl 8) or
            blue.coerceIn(0, 255).toLong()

    fun mix(first: Long, second: Long, fraction: Float): Long {
        val f = fraction.coerceIn(0f, 1f)
        return argb(
            255,
            kotlin.math.round(red(first) + (red(second) - red(first)) * f).toInt(),
            kotlin.math.round(green(first) + (green(second) - green(first)) * f).toInt(),
            kotlin.math.round(blue(first) + (blue(second) - blue(first)) * f).toInt(),
        )
    }

    fun withAlpha(argb: Long, alpha: Float): Long {
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        return argb(a, red(argb), green(argb), blue(argb))
    }

    fun relativeLuminance(argb: Long): Double {
        fun channel(value: Int): Double {
            val s = value / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(red(argb)) + 0.7152 * channel(green(argb)) + 0.0722 * channel(blue(argb))
    }

    fun contrastRatio(first: Long, second: Long): Double {
        val a = relativeLuminance(first)
        val b = relativeLuminance(second)
        val lighter = max(a, b)
        val darker = min(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun contrastOn(background: Long): Long {
        val darkText = 0xFF171717
        val lightText = 0xFFFFFFFF
        return if (contrastRatio(darkText, background) >= contrastRatio(lightText, background)) {
            darkText
        } else {
            lightText
        }
    }

    /** Composites a translucent foreground over a solid backdrop using source-over alpha. */
    fun composite(foreground: Long, foregroundAlpha: Float, background: Long): Long {
        val a = foregroundAlpha.coerceIn(0f, 1f)
        return argb(
            255,
            kotlin.math.round(red(background) * (1f - a) + red(foreground) * a).toInt(),
            kotlin.math.round(green(background) * (1f - a) + green(foreground) * a).toInt(),
            kotlin.math.round(blue(background) * (1f - a) + blue(foreground) * a).toInt(),
        )
    }
}

data class PaletteSpec(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
    val outlineVariant: Long,
    val surfaceContainerLowest: Long,
    val surfaceContainerLow: Long,
    val surfaceContainer: Long,
    val surfaceContainerHigh: Long,
    val surfaceContainerHighest: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val inverseSurface: Long,
    val inverseOnSurface: Long,
    val inversePrimary: Long,
)

data class ThemeSpec(
    val id: String,
    val label: String,
    val description: String,
    val glass: Boolean,
    val scrimAlpha: Float,
    val light: PaletteSpec,
    val dark: PaletteSpec,
    val dynamic: Boolean = false,
)

object ThemeCatalog {
    const val DEFAULT_THEME_ID = "terracotta"
    const val DYNAMIC_THEME_ID = "dynamic"
    const val FROST_GLASS_ID = "frost_glass"
    const val MIDNIGHT_GLASS_ID = "midnight_glass"
    const val AURORA_ID = "aurora"

    private val white = 0xFFFFFFFF
    private val black = 0xFF000000
    private const val GLASS_SURFACE_ALPHA = 0.80f
    private const val STANDARD_SURFACE_ALPHA = 1f
    private const val GLASS_SCRIM_ALPHA = 0.64f
    private const val STANDARD_SCRIM_ALPHA = 0.68f

    private val terracottaLight = PaletteSpec(
        primary = 0xFFB54A2A,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFF8DCD1,
        onPrimaryContainer = 0xFF5A1F0D,
        secondary = 0xFF486B52,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFDCE8DC,
        onSecondaryContainer = 0xFF16301D,
        tertiary = 0xFF8A5A00,
        onTertiary = 0xFFFFFFFF,
        tertiaryContainer = 0xFFF7E6C4,
        onTertiaryContainer = 0xFF3A2700,
        background = 0xFFF8F5EE,
        onBackground = 0xFF1D1917,
        surface = 0xFFF8F5EE,
        onSurface = 0xFF1D1917,
        surfaceVariant = 0xFFECE5D8,
        onSurfaceVariant = 0xFF5E554C,
        outline = 0xFF8C8073,
        outlineVariant = 0xFFDDD3C3,
        surfaceContainerLowest = 0xFFFFFDF8,
        surfaceContainerLow = 0xFFF4F0E6,
        surfaceContainer = 0xFFEFE9DD,
        surfaceContainerHigh = 0xFFE9E2D4,
        surfaceContainerHighest = 0xFFE2DAC9,
        error = 0xFFB3261E,
        onError = 0xFFFFFFFF,
        errorContainer = 0xFFF9DEDC,
        onErrorContainer = 0xFF410E0B,
        inverseSurface = 0xFF1D1917,
        inverseOnSurface = 0xFFF8F5EE,
        inversePrimary = 0xFFF08A68,
    )

    private val terracottaDark = PaletteSpec(
        primary = 0xFFF08A68,
        onPrimary = 0xFF4A1707,
        primaryContainer = 0xFF6B2A14,
        onPrimaryContainer = 0xFFFFDBCF,
        secondary = 0xFFA9CDB2,
        onSecondary = 0xFF12301B,
        secondaryContainer = 0xFF2C4A36,
        onSecondaryContainer = 0xFFC5E9CE,
        tertiary = 0xFFE8BA6A,
        onTertiary = 0xFF3A2700,
        tertiaryContainer = 0xFF5A3D00,
        onTertiaryContainer = 0xFFFFDEA6,
        background = 0xFF171310,
        onBackground = 0xFFEDE6DA,
        surface = 0xFF171310,
        onSurface = 0xFFEDE6DA,
        surfaceVariant = 0xFF3A322B,
        onSurfaceVariant = 0xFFCDC2B4,
        outline = 0xFF978B7D,
        outlineVariant = 0xFF4A4037,
        surfaceContainerLowest = 0xFF110E0C,
        surfaceContainerLow = 0xFF1E1916,
        surfaceContainer = 0xFF241E1A,
        surfaceContainerHigh = 0xFF2D2621,
        surfaceContainerHighest = 0xFF38302A,
        error = 0xFFFFB4AB,
        onError = 0xFF690005,
        errorContainer = 0xFF93000A,
        onErrorContainer = 0xFFFFDAD6,
        inverseSurface = 0xFFEDE6DA,
        inverseOnSurface = 0xFF171310,
        inversePrimary = 0xFFB54A2A,
    )

    private fun derivedPalette(
        dark: Boolean,
        primary: Long,
        secondary: Long,
        tertiary: Long,
        background: Long,
        surface: Long,
        surfaceVariant: Long,
        onSurface: Long,
        onSurfaceVariant: Long,
    ): PaletteSpec {
        val onPrimary = ColorMath.contrastOn(primary)
        val onSecondary = ColorMath.contrastOn(secondary)
        val onTertiary = ColorMath.contrastOn(tertiary)
        val surfaceTintTarget = if (dark) white else black
        val containerTint = if (dark) black else white
        val containerTextTint = if (dark) white else black
        val primaryContainer = ColorMath.mix(primary, containerTint, if (dark) 0.62f else 0.82f)
        val onPrimaryContainer = ColorMath.mix(primary, containerTextTint, if (dark) 0.86f else 0.50f)
        val secondaryContainer = ColorMath.mix(secondary, containerTint, if (dark) 0.62f else 0.82f)
        val onSecondaryContainer = ColorMath.mix(secondary, containerTextTint, if (dark) 0.86f else 0.50f)
        val tertiaryContainer = ColorMath.mix(tertiary, containerTint, if (dark) 0.62f else 0.80f)
        val onTertiaryContainer = ColorMath.mix(tertiary, containerTextTint, if (dark) 0.86f else 0.50f)
        val error = if (dark) 0xFFFFB4AB else 0xFFB3261E
        val onError = if (dark) 0xFF690005 else 0xFFFFFFFF
        val errorContainer = if (dark) 0xFF93000A else 0xFFF9DEDC
        val onErrorContainer = if (dark) 0xFFFFDAD6 else 0xFF410E0B
        val inverseSurface = if (dark) {
            ColorMath.mix(background, white, 0.86f)
        } else {
            ColorMath.mix(background, black, 0.82f)
        }
        val inverseOnSurface = if (dark) {
            ColorMath.mix(onSurface, black, 0.86f)
        } else {
            ColorMath.mix(onSurface, white, 0.86f)
        }
        return PaletteSpec(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = background,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            outline = ColorMath.mix(onSurface, surface, 0.45f),
            outlineVariant = ColorMath.mix(onSurface, surface, 0.78f),
            surfaceContainerLowest = if (dark) {
                ColorMath.mix(surface, black, 0.30f)
            } else {
                ColorMath.mix(surface, surfaceTintTarget, 0.55f)
            },
            surfaceContainerLow = ColorMath.mix(surface, onSurface, if (dark) 0.04f else 0.025f),
            surfaceContainer = ColorMath.mix(surface, onSurface, if (dark) 0.07f else 0.055f),
            surfaceContainerHigh = ColorMath.mix(surface, onSurface, if (dark) 0.11f else 0.085f),
            surfaceContainerHighest = ColorMath.mix(surface, onSurface, if (dark) 0.15f else 0.12f),
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            inversePrimary = ColorMath.mix(primary, if (dark) black else white, 0.35f),
        )
    }

    private val terracotta = ThemeSpec(
        id = DEFAULT_THEME_ID,
        label = "Warm Terracotta",
        description = "Sonara's original warm paper, espresso ink and terracotta accent",
        glass = false,
        scrimAlpha = STANDARD_SCRIM_ALPHA,
        light = terracottaLight,
        dark = terracottaDark,
    )

    private val frostGlass = ThemeSpec(
        id = FROST_GLASS_ID,
        label = "Frost Glass",
        description = "Cool translucent glass surfaces with an ice-blue accent",
        glass = true,
        scrimAlpha = GLASS_SCRIM_ALPHA,
        light = derivedPalette(
            dark = false,
            primary = 0xFF2F6FED,
            secondary = 0xFF54749A,
            tertiary = 0xFF7C5CDB,
            background = 0xFFEEF3FA,
            surface = 0xFFF4F8FD,
            surfaceVariant = 0xFFE1E9F3,
            onSurface = 0xFF14202B,
            onSurfaceVariant = 0xFF485968,
        ),
        dark = derivedPalette(
            dark = true,
            primary = 0xFF8FB8FF,
            secondary = 0xFF9FB8D4,
            tertiary = 0xFFC0A8FF,
            background = 0xFF0D1520,
            surface = 0xFF131D2A,
            surfaceVariant = 0xFF263547,
            onSurface = 0xFFE7EEF7,
            onSurfaceVariant = 0xFFA9B7C7,
        ),
    )

    private val midnightGlass = ThemeSpec(
        id = MIDNIGHT_GLASS_ID,
        label = "Midnight Glass",
        description = "Deep indigo glass with a cool cyan glow",
        glass = true,
        scrimAlpha = GLASS_SCRIM_ALPHA,
        light = derivedPalette(
            dark = false,
            primary = 0xFF3D4E8A,
            secondary = 0xFF2E6B75,
            tertiary = 0xFF7A4E9E,
            background = 0xFFEFF0F8,
            surface = 0xFFF5F6FC,
            surfaceVariant = 0xFFE2E4F2,
            onSurface = 0xFF14172A,
            onSurfaceVariant = 0xFF4B5069,
        ),
        dark = derivedPalette(
            dark = true,
            primary = 0xFF8EA8FF,
            secondary = 0xFF7AD0D8,
            tertiary = 0xFFD3A6FF,
            background = 0xFF090B17,
            surface = 0xFF101326,
            surfaceVariant = 0xFF232842,
            onSurface = 0xFFE9EBFF,
            onSurfaceVariant = 0xFFAEB5D6,
        ),
    )

    private val aurora = ThemeSpec(
        id = AURORA_ID,
        label = "Aurora",
        description = "Vivid teal and violet inspired by northern lights",
        glass = false,
        scrimAlpha = STANDARD_SCRIM_ALPHA,
        light = derivedPalette(
            dark = false,
            primary = 0xFF0F766E,
            secondary = 0xFF6D4AA8,
            tertiary = 0xFFB45309,
            background = 0xFFEDF7F4,
            surface = 0xFFF4FBF9,
            surfaceVariant = 0xFFDCEEE9,
            onSurface = 0xFF10201D,
            onSurfaceVariant = 0xFF445C56,
        ),
        dark = derivedPalette(
            dark = true,
            primary = 0xFF5EEAD4,
            secondary = 0xFFC4A4FF,
            tertiary = 0xFFF5B971,
            background = 0xFF091714,
            surface = 0xFF0F211D,
            surfaceVariant = 0xFF1E3731,
            onSurface = 0xFFE4F5F0,
            onSurfaceVariant = 0xFFA3BFB7,
        ),
    )

    private val dynamic = ThemeSpec(
        id = DYNAMIC_THEME_ID,
        label = "System colors",
        description = "Material You colors from the phone wallpaper on Android 12+",
        glass = false,
        scrimAlpha = STANDARD_SCRIM_ALPHA,
        light = terracottaLight,
        dark = terracottaDark,
        dynamic = true,
    )

    val all: List<ThemeSpec> = listOf(terracotta, frostGlass, midnightGlass, aurora, dynamic)
    val byId: Map<String, ThemeSpec> = all.associateBy { it.id }

    fun find(id: String?): ThemeSpec = byId[id] ?: terracotta

    /** Resolves legacy `dynamic_color` preference alongside the newer theme id. */
    fun effectiveThemeId(themeId: String?, dynamicColor: Boolean): String {
        if (themeId == DYNAMIC_THEME_ID || dynamicColor) return DYNAMIC_THEME_ID
        return find(themeId).id
    }

    fun surfaceAlpha(spec: ThemeSpec): Float = if (spec.glass) GLASS_SURFACE_ALPHA else STANDARD_SURFACE_ALPHA

    /**
     * Accent used for the playback notification. The dynamic theme falls back to the terracotta
     * accent; the Android notification provider may substitute a system Material You accent when
     * available.
     */
    fun notificationAccent(themeId: String?, dynamicColor: Boolean, dark: Boolean): Long {
        val spec = find(effectiveThemeId(themeId, dynamicColor))
        return if (spec.dynamic) {
            (if (dark) terracotta.dark else terracotta.light).primary
        } else {
            (if (dark) spec.dark else spec.light).primary
        }
    }
}

data class AppearanceState(
    val themeId: String = ThemeCatalog.DEFAULT_THEME_ID,
    val dynamicColor: Boolean = false,
    val selectedWallpaperId: String = WallpaperCatalog.DEFAULT_ID,
    val effectiveWallpaperId: String = WallpaperCatalog.DEFAULT_ID,
    val theme: ThemeSpec = ThemeCatalog.find(ThemeCatalog.DEFAULT_THEME_ID),
    val wallpaper: WallpaperOption = WallpaperCatalog.find(WallpaperCatalog.DEFAULT_ID)
        ?: WallpaperCatalog.preinstalled.first(),
    val hasCustomStatic: Boolean = false,
    val hasCustomLive: Boolean = false,
    val customStaticPath: String? = null,
    val customLivePath: String? = null,
    val customStaticVersion: Long = 0L,
    val customLiveVersion: Long = 0L,
) {
    /** True only when the user picked a wallpaper; the default theme background stays opaque. */
    val wallpaperActive: Boolean get() = effectiveWallpaperId != WallpaperCatalog.NONE_ID
}

object AppearanceResolver {
    fun resolve(
        themeId: String?,
        dynamicColor: Boolean,
        selectedWallpaperId: String?,
        hasCustomStatic: Boolean,
        hasCustomLive: Boolean,
        customStaticPath: String? = null,
        customLivePath: String? = null,
        customStaticVersion: Long = 0L,
        customLiveVersion: Long = 0L,
    ): AppearanceState {
        val effectiveThemeId = ThemeCatalog.effectiveThemeId(themeId, dynamicColor)
        val effectiveWallpaperId = WallpaperCatalog.resolveSelection(
            selectedWallpaperId,
            hasCustomStatic,
            hasCustomLive,
        )
        return AppearanceState(
            themeId = effectiveThemeId,
            dynamicColor = effectiveThemeId == ThemeCatalog.DYNAMIC_THEME_ID,
            selectedWallpaperId = selectedWallpaperId ?: WallpaperCatalog.DEFAULT_ID,
            effectiveWallpaperId = effectiveWallpaperId,
            theme = ThemeCatalog.find(effectiveThemeId),
            wallpaper = WallpaperCatalog.find(effectiveWallpaperId)
                ?: WallpaperCatalog.find(WallpaperCatalog.DEFAULT_ID)
                ?: WallpaperCatalog.preinstalled.first(),
            hasCustomStatic = hasCustomStatic,
            hasCustomLive = hasCustomLive,
            customStaticPath = customStaticPath,
            customLivePath = customLivePath,
            customStaticVersion = customStaticVersion,
            customLiveVersion = customLiveVersion,
        )
    }
}
