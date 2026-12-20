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

// Scholentra visual system aligned with scholentra.co.za.
// Website palette: pure yellow, white, deep navy and charcoal.
// Android uses the platform sans-serif family for consistent offline rendering.

val Navy = Color(0xFF172B40)
val NavyDeep = Color(0xFF102235)
val NavySecondary = Color(0xFFF3F6F8)
val NavyElevated = Color(0xFFEDF1F4)
val NavyMist = Color(0xFFFFF4B8)

val Gold = Color(0xFFFFD400)
val SoftGold = Color(0xFFFFE766)
val PaleGold = Color(0xFFFFF9D6)
val AccentText = Color(0xFF172B40)

val Blue = Color(0xFF172B40)
val BlueBright = Color(0xFF243D57)
val BlueMist = Color(0xFFFFF4B8)

val Teal = Color(0xFF0F766E)
val TealMist = Color(0xFFE6F4F1)

val Ink = Color(0xFF252525)
val Pale = Color(0xFFFFFFFF)
val Surface = Color(0xFFFFFFFF)
val Muted = Color(0xFF667085)
val Hairline = Color(0xFFE5E7EB)

val Success = Color(0xFF16803C)
val SuccessMist = Color(0xFFEAF6ED)
val Warning = Color(0xFF9A6700)
val WarningMist = Color(0xFFFFF4D6)
val Danger = Color(0xFFB42318)
val DangerMist = Color(0xFFFEECEB)

val HubColorScheme = lightColorScheme(
    primary = Blue,
    onPrimary = Color(0xFF202020),
    primaryContainer = PaleGold,
    onPrimaryContainer = Ink,
    secondary = Navy,
    onSecondary = Color.White,
    secondaryContainer = NavySecondary,
    onSecondaryContainer = Navy,
    tertiary = Teal,
    onTertiary = Color.White,
    tertiaryContainer = TealMist,
    onTertiaryContainer = Teal,
    background = Pale,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF6F7F9),
    onSurfaceVariant = Muted,
    outline = Hairline,
    outlineVariant = Hairline,
    error = Danger,
    onError = Color.White
)

val HubShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(11.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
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
    val gutter: Dp = 18.dp
}

object Radius {
    val chip: Dp = 999.dp
    val small: Dp = 8.dp
    val card: Dp = 11.dp
    val panel: Dp = 16.dp
}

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
