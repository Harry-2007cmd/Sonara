package dev.sonara.player.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SonaraLightPrimary,
    onPrimary = SonaraLightOnPrimary,
    primaryContainer = SonaraLightPrimaryContainer,
    onPrimaryContainer = SonaraLightOnPrimaryContainer,
    secondary = SonaraLightSecondary,
    onSecondary = SonaraLightOnSecondary,
    secondaryContainer = SonaraLightSecondaryContainer,
    onSecondaryContainer = SonaraLightOnSecondaryContainer,
    tertiary = SonaraLightTertiary,
    onTertiary = SonaraLightOnTertiary,
    tertiaryContainer = SonaraLightTertiaryContainer,
    onTertiaryContainer = SonaraLightOnTertiaryContainer,
    background = SonaraLightBackground,
    onBackground = SonaraLightOnBackground,
    surface = SonaraLightSurface,
    onSurface = SonaraLightOnSurface,
    surfaceVariant = SonaraLightSurfaceVariant,
    onSurfaceVariant = SonaraLightOnSurfaceVariant,
    outline = SonaraLightOutline,
    outlineVariant = SonaraLightOutlineVariant,
    surfaceContainerLowest = SonaraLightSurfaceContainerLowest,
    surfaceContainerLow = SonaraLightSurfaceContainerLow,
    surfaceContainer = SonaraLightSurfaceContainer,
    surfaceContainerHigh = SonaraLightSurfaceContainerHigh,
    surfaceContainerHighest = SonaraLightSurfaceContainerHighest,
    error = SonaraLightError,
    onError = SonaraLightOnError,
    errorContainer = SonaraLightErrorContainer,
    onErrorContainer = SonaraLightOnErrorContainer,
    inverseSurface = EspressoInk,
    inverseOnSurface = WarmOatmeal,
    inversePrimary = SonaraDarkPrimary,
)

private val DarkColorScheme = darkColorScheme(
    primary = SonaraDarkPrimary,
    onPrimary = SonaraDarkOnPrimary,
    primaryContainer = SonaraDarkPrimaryContainer,
    onPrimaryContainer = SonaraDarkOnPrimaryContainer,
    secondary = SonaraDarkSecondary,
    onSecondary = SonaraDarkOnSecondary,
    secondaryContainer = SonaraDarkSecondaryContainer,
    onSecondaryContainer = SonaraDarkOnSecondaryContainer,
    tertiary = SonaraDarkTertiary,
    onTertiary = SonaraDarkOnTertiary,
    tertiaryContainer = SonaraDarkTertiaryContainer,
    onTertiaryContainer = SonaraDarkOnTertiaryContainer,
    background = SonaraDarkBackground,
    onBackground = SonaraDarkOnBackground,
    surface = SonaraDarkSurface,
    onSurface = SonaraDarkOnSurface,
    surfaceVariant = SonaraDarkSurfaceVariant,
    onSurfaceVariant = SonaraDarkOnSurfaceVariant,
    outline = SonaraDarkOutline,
    outlineVariant = SonaraDarkOutlineVariant,
    surfaceContainerLowest = SonaraDarkSurfaceContainerLowest,
    surfaceContainerLow = SonaraDarkSurfaceContainerLow,
    surfaceContainer = SonaraDarkSurfaceContainer,
    surfaceContainerHigh = SonaraDarkSurfaceContainerHigh,
    surfaceContainerHighest = SonaraDarkSurfaceContainerHighest,
    error = SonaraDarkError,
    onError = SonaraDarkOnError,
    errorContainer = SonaraDarkErrorContainer,
    onErrorContainer = SonaraDarkOnErrorContainer,
    inverseSurface = SonaraDarkOnBackground,
    inverseOnSurface = SonaraDarkBackground,
    inversePrimary = SonaraLightPrimary,
)

private val SonaraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SonaraTheme(
    // Off by default so the warm terracotta identity shows. Users can opt in from Settings.
    dynamicColor: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonaraTypography,
        shapes = SonaraShapes,
        content = content,
    )
}
