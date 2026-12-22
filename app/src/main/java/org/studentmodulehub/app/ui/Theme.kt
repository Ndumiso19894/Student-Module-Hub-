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

// Scholentra Academic palette from the approved Stitch design system.
// Compatibility aliases below map former gold tokens to cobalt, never gold.
val PrimaryCobalt = Color(0xFF0037B0)
val PrimaryCobaltContainer = Color(0xFFE0E7FF)
val SecondarySage = Color(0xFF176B4B)
val SecondarySageContainer = Color(0xFFD1FAE5)

val Navy = Color(0xFF1A1B23)
val NavyDeep = Color(0xFF11131B)
val NavySecondary = Color(0xFFF3F2FE)
val NavyElevated = Color(0xFFEDEDF9)
val NavyMist = PrimaryCobaltContainer

val Gold = PrimaryCobalt
val SoftGold = Color(0xFFB7C4FF)
val PaleGold = PrimaryCobaltContainer
val AccentText = PrimaryCobalt

val Blue = PrimaryCobalt
val BlueBright = Color(0xFF1D4ED8)
val BlueMist = PrimaryCobaltContainer

val Teal = SecondarySage
val TealMist = SecondarySageContainer

val Ink = Color(0xFF1A1B23)
val Pale = Color(0xFFFAF8FF)
val Surface = Color(0xFFFFFFFF)
val Muted = Color(0xFF434655)
val Hairline = Color(0xFFC4C5D7)

val Success = Color(0xFF176B4B)
val SuccessMist = Color(0xFFD1FAE5)
val Warning = Color(0xFF9A6700)
val WarningMist = Color(0xFFFFF4D6)
val Danger = Color(0xFFBA1A1A)
val DangerMist = Color(0xFFFFDAD6)

val HubColorScheme = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = PaleGold,
    onPrimaryContainer = Ink,
    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = SecondarySageContainer,
    onSecondaryContainer = Color(0xFF003824),
    tertiary = Color(0xFF0369A1),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF0C4A6E),
    background = Pale,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDEDF9),
    onSurfaceVariant = Muted,
    outline = Color(0xFF747686),
    outlineVariant = Hairline,
    error = Danger,
    onError = Color.White
)

val HubShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

object Space {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val gutter: Dp = 16.dp
}

object Radius {
    val chip: Dp = 999.dp
    val small: Dp = 4.dp
    val card: Dp = 6.dp
    val panel: Dp = 8.dp
}

val TouchTarget: Dp = 48.dp

private val DisplaySans = FontFamily.SansSerif
private val CleanSans = FontFamily.SansSerif

val HubTypography = Typography(
    displaySmall = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.25).sp),
    headlineMedium = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = DisplaySans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = CleanSans, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = CleanSans, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = CleanSans, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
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
