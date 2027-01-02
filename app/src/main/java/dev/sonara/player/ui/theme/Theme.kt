package dev.sonara.player.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.sonara.player.appearance.PaletteSpec
import dev.sonara.player.appearance.ThemeCatalog
import dev.sonara.player.appearance.ThemeSpec

data class SonaraThemeStyle(
    val spec: ThemeSpec,
    val dark: Boolean,
    val glass: Boolean,
    val surfaceAlpha: Float,
)

val LocalSonaraThemeStyle = staticCompositionLocalOf {
    val spec = ThemeCatalog.find(ThemeCatalog.DEFAULT_THEME_ID)
    SonaraThemeStyle(spec = spec, dark = false, glass = spec.glass, surfaceAlpha = ThemeCatalog.surfaceAlpha(spec))
}

private val SonaraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun PaletteSpec.toColorScheme(surfaceAlpha: Float): ColorScheme = lightColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary),
    onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary),
    onTertiary = Color(onTertiary),
    tertiaryContainer = Color(tertiaryContainer),
    onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(background),
    onBackground = Color(onBackground),
    surface = Color(surface),
    onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant),
    onSurfaceVariant = Color(onSurfaceVariant),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    surfaceContainerLowest = Color(surfaceContainerLowest).copy(alpha = surfaceAlpha),
    surfaceContainerLow = Color(surfaceContainerLow).copy(alpha = surfaceAlpha),
    surfaceContainer = Color(surfaceContainer).copy(alpha = surfaceAlpha),
    surfaceContainerHigh = Color(surfaceContainerHigh).copy(alpha = surfaceAlpha),
    surfaceContainerHighest = Color(surfaceContainerHighest).copy(alpha = surfaceAlpha),
    error = Color(error),
    onError = Color(onError),
    errorContainer = Color(errorContainer),
    onErrorContainer = Color(onErrorContainer),
    inverseSurface = Color(inverseSurface),
    inverseOnSurface = Color(inverseOnSurface),
    inversePrimary = Color(inversePrimary),
)

private fun PaletteSpec.toDarkColorScheme(surfaceAlpha: Float): ColorScheme = darkColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary),
    onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary),
    onTertiary = Color(onTertiary),
    tertiaryContainer = Color(tertiaryContainer),
    onTertiaryContainer = Color(onTertiaryContainer),
    background = Color(background),
    onBackground = Color(onBackground),
    surface = Color(surface),
    onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant),
    onSurfaceVariant = Color(onSurfaceVariant),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    surfaceContainerLowest = Color(surfaceContainerLowest).copy(alpha = surfaceAlpha),
    surfaceContainerLow = Color(surfaceContainerLow).copy(alpha = surfaceAlpha),
    surfaceContainer = Color(surfaceContainer).copy(alpha = surfaceAlpha),
    surfaceContainerHigh = Color(surfaceContainerHigh).copy(alpha = surfaceAlpha),
    surfaceContainerHighest = Color(surfaceContainerHighest).copy(alpha = surfaceAlpha),
    error = Color(error),
    onError = Color(onError),
    errorContainer = Color(errorContainer),
    onErrorContainer = Color(onErrorContainer),
    inverseSurface = Color(inverseSurface),
    inverseOnSurface = Color(inverseOnSurface),
    inversePrimary = Color(inversePrimary),
)

@Composable
fun SonaraTheme(
    themeId: String = ThemeCatalog.DEFAULT_THEME_ID,
    dynamicColor: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val effectiveId = ThemeCatalog.effectiveThemeId(themeId, dynamicColor)
    val spec = ThemeCatalog.find(effectiveId)
    val surfaceAlpha = ThemeCatalog.surfaceAlpha(spec)
    val useSystemDynamic = spec.dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useSystemDynamic -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> spec.dark.toDarkColorScheme(surfaceAlpha)
        else -> spec.light.toColorScheme(surfaceAlpha)
    }

    CompositionLocalProvider(
        LocalSonaraThemeStyle provides SonaraThemeStyle(
            spec = spec,
            dark = darkTheme,
            glass = spec.glass,
            surfaceAlpha = surfaceAlpha,
        ),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SonaraTypography,
            shapes = SonaraShapes,
            content = content,
        )
    }
}
