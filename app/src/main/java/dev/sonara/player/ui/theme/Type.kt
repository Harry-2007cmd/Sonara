package dev.sonara.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Editorial serif for display/headline/large titles, plain sans for everything you read in lists,
 * monospace for tiny technical labels (times, pills). Uses system font families so no font files
 * need to be bundled and the app stays fully offline.
 */
val SonaraTypography: Typography = Typography().let { base ->
    val serif = FontFamily.Serif
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        displayMedium = base.displayMedium.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        displaySmall = base.displaySmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineLarge = base.headlineLarge.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        labelSmall = base.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.4.sp),
    )
}
