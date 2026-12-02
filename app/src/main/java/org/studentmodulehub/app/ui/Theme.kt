package org.studentmodulehub.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Student Module Hub 2.0 — "Academic Prestige" design system.
 *
 * Foundation: deep navy. Primary action: rich blue. Identity accent: gold.
 * Interactive highlight: teal. Readability: white and soft neutrals.
 */

// ---- Foundation -----------------------------------------------------------
val Navy = Color(0xFF071B35)
val NavyDeep = Color(0xFF06101F)
val NavySecondary = Color(0xFF102B4C)
val NavyElevated = Color(0xFF1B3C60)
val NavyMist = Color(0xFFE8EEF6)

// ---- Identity -------------------------------------------------------------
val Gold = Color(0xFFD6AD55)
val SoftGold = Color(0xFFE9C982)
val PaleGold = Color(0xFFFBF3DE)
val AccentText = Color(0xFF8A6A1E)   // gold that stays legible on white

// ---- Action ---------------------------------------------------------------
val Blue = Color(0xFF1E56A0)
val BlueBright = Color(0xFF2A6FD6)
val BlueMist = Color(0xFFE7EFFB)

// ---- Interactive highlight -------------------------------------------------
val Teal = Color(0xFF0F7A6C)
val TealMist = Color(0xFFE1F2EF)

// ---- Neutrals -------------------------------------------------------------
val Ink = Color(0xFF101828)
val Pale = Color(0xFFF6F8FB)
val Surface = Color(0xFFFFFFFF)
val Muted = Color(0xFF55657D)
val Hairline = Color(0xFFDCE3EE)

// ---- Status ---------------------------------------------------------------
val Success = Color(0xFF1B7F4B)
val SuccessMist = Color(0xFFE4F4EA)
val Warning = Color(0xFF9A6100)
val WarningMist = Color(0xFFFDF2DC)
val Danger = Color(0xFFB42318)
val DangerMist = Color(0xFFFDECEA)

val HubColorScheme = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = BlueMist,
    onPrimaryContainer = Navy,
    secondary = Navy,
    onSecondary = Color.White,
    secondaryContainer = NavyMist,
    onSecondaryContainer = Navy,
    tertiary = Teal,
    onTertiary = Color.White,
    tertiaryContainer = TealMist,
    onTertiaryContainer = Navy,
    background = Pale,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF1F7),
    onSurfaceVariant = Muted,
    outline = Color(0xFFC6D0DF),
    outlineVariant = Hairline,
    error = Danger,
    onError = Color.White
)

val HubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Spacing rhythm. Every padding/gap in the app comes from this scale so that
 * alignment stays consistent across screens.
 */
object Space {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    /** Standard page gutter. */
    val gutter: Dp = 18.dp
}

object Radius {
    val chip: Dp = 999.dp
    val small: Dp = 12.dp
    val card: Dp = 18.dp
    val panel: Dp = 24.dp
}

/** Minimum accessible touch target (Android guideline is 48dp). */
val TouchTarget: Dp = 48.dp

private val AcademicSerif = FontFamily.Serif
private val CleanSans = FontFamily.SansSerif

val HubTypography = Typography(
    displaySmall = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineLarge = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 33.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 29.sp),
    headlineSmall = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = CleanSans, fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = CleanSans, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = CleanSans, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp)
)

@Composable
fun StudentModuleHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HubColorScheme,
        shapes = HubShapes,
        typography = HubTypography,
        content = content
    )
}
