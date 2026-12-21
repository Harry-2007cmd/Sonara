package dev.sonara.player.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = SonaraPrimary,
    onPrimary = SonaraOnPrimary,
    primaryContainer = SonaraPrimaryContainer,
    onPrimaryContainer = SonaraOnPrimaryContainer,
    secondary = SonaraSecondary,
    onSecondary = SonaraOnSecondary,
    secondaryContainer = SonaraSecondaryContainer,
    onSecondaryContainer = SonaraOnSecondaryContainer,
    background = SonaraBackground,
    onBackground = SonaraOnBackground,
    surface = SonaraSurface,
    onSurface = SonaraOnSurface,
    surfaceVariant = SonaraSurfaceVariant,
    onSurfaceVariant = SonaraOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0A0C10),
    surfaceContainerLow = Color(0xFF171A20),
    surfaceContainer = Color(0xFF1D2128),
    surfaceContainerHigh = Color(0xFF262B34),
    surfaceContainerHighest = Color(0xFF313743),
    error = SonaraError,
    onError = SonaraOnError,
)

private val LightColorScheme = lightColorScheme(
    primary = SonaraLightPrimary,
    onPrimary = SonaraLightOnPrimary,
    primaryContainer = SonaraLightPrimaryContainer,
    onPrimaryContainer = SonaraLightOnPrimaryContainer,
    secondary = SonaraLightSecondary,
    onSecondary = SonaraLightOnSecondary,
    secondaryContainer = SonaraLightSecondaryContainer,
    onSecondaryContainer = SonaraLightOnSecondaryContainer,
    background = SonaraLightBackground,
    onBackground = SonaraLightOnBackground,
    surface = SonaraLightSurface,
    onSurface = SonaraLightOnSurface,
    surfaceVariant = SonaraLightSurfaceVariant,
    onSurfaceVariant = SonaraLightOnSurfaceVariant,
    error = SonaraLightError,
    onError = SonaraLightOnError,
)

@Composable
fun SonaraTheme(
    dynamicColor: Boolean = true,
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
        content = content,
    )
}
