package dev.sonara.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Editorial serif for display/headline/title text, plain sans for everything you read in lists.
 * Uses system font families so no font files need to be bundled and the app stays fully offline.
 */
val SonaraTypography: Typography = Typography().let { base ->
    val serif = FontFamily.Serif
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        displayMedium = base.displayMedium.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        displaySmall = base.displaySmall.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        headlineLarge = base.headlineLarge.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        headlineMedium = base.headlineMedium.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        headlineSmall = base.headlineSmall.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        titleLarge = base.titleLarge.copy(fontFamily = serif, fontWeight = FontWeight.Medium),
        labelSmall = base.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    )
}
