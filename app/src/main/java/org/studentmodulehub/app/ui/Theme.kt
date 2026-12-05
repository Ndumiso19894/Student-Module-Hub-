package org.studentmodulehub.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Studymate — Template D "Study OS" dark design system.
 *
 * Dark navy foundation (#0B1220), dark slate cards (#151E32), bright blue
 * primary actions (#3B82F6), amber accent (#F59E0B) for stars/progress,
 * teal for positive states, and light text (#F1F5F9) throughout.
 *
 * Token semantics (unchanged names, dark values):
 * - [Navy] is the dark background / hero colour (not a text colour).
 * - [Ink] is the primary text colour on dark surfaces.
 * - [Surface] is the dark card colour; [Pale] is the dark page background.
 * - [Muted] is secondary text on dark; [Hairline] is borders on dark.
 *
 * UI-only change: navigation, routes, backend and workflows are untouched.
 */

// ---- Foundation -----------------------------------------------------------
val Navy = Color(0xFF0B1220)
val NavyDeep = Color(0xFF070D18)
val NavySecondary = Color(0xFF151E32)
val NavyElevated = Color(0xFF1E2A44)
val NavyMist = Color(0xFF1E3A5F)

// ---- Identity -------------------------------------------------------------
val Gold = Color(0xFFF59E0B)
val SoftGold = Color(0xFFFCD34D)
val PaleGold = Color(0xFF422006)
val AccentText = Color(0xFF93C5FD)

// ---- Action ---------------------------------------------------------------
val Blue = Color(0xFF3B82F6)
val BlueBright = Color(0xFF60A5FA)
val BlueMist = Color(0xFF1E3A5F)

// ---- Interactive highlight -------------------------------------------------
val Teal = Color(0xFF2DD4BF)
val TealMist = Color(0xFF134E4A)

// ---- Neutrals -------------------------------------------------------------
val Ink = Color(0xFFF1F5F9)
val Pale = Color(0xFF0B1220)
val Surface = Color(0xFF151E32)
val Muted = Color(0xFF94A3B8)
val Hairline = Color(0xFF24314D)

// ---- Status ---------------------------------------------------------------
val Success = Color(0xFF34D399)
val SuccessMist = Color(0xFF064E3B)
val Warning = Color(0xFFFBBF24)
val WarningMist = Color(0xFF451A03)
val Danger = Color(0xFFF87171)
val DangerMist = Color(0xFF450A0A)

val HubColorScheme = darkColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = BlueMist,
    onPrimaryContainer = Ink,
    secondary = NavySecondary,
    onSecondary = Ink,
    secondaryContainer = NavyMist,
    onSecondaryContainer = Ink,
    tertiary = Teal,
    onTertiary = Navy,
    tertiaryContainer = TealMist,
    onTertiaryContainer = Ink,
    background = Pale,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = Muted,
    outline = Hairline,
    outlineVariant = Hairline,
    error = Danger,
    onError = Navy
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

private val DisplaySans = FontFamily.SansSerif
private val CleanSans = FontFamily.SansSerif

val HubTypography = Typography(
    displaySmall = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineLarge = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 33.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 29.sp),
    headlineSmall = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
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
fun StudymateTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HubColorScheme,
        shapes = HubShapes,
        typography = HubTypography,
        content = content
    )
}
