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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Inspirational Navy & Gold design system. */
val Navy = Color(0xFF071B35)
val NavySecondary = Color(0xFF102B4C)
val NavyElevated = Color(0xFF173A63)
val Gold = Color(0xFFD6AD55)
val SoftGold = Color(0xFFE9C982)
val PaleGold = Color(0xFFFBF4E3)
val Pale = Color(0xFFF5F7FA)
val Muted = Color(0xFF5B6B82)
val AccentText = Color(0xFF7A5A18)
val Hairline = Color(0xFFDFE5EE)

// Retained names used by existing screens; they now resolve to accessible gold/navy tones.
val Blue = AccentText
val Teal = AccentText

val HubColorScheme = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = NavySecondary,
    onPrimaryContainer = Color.White,
    secondary = Gold,
    onSecondary = Navy,
    secondaryContainer = PaleGold,
    onSecondaryContainer = Navy,
    tertiary = SoftGold,
    onTertiary = Navy,
    background = Pale,
    onBackground = Navy,
    surface = Color.White,
    onSurface = Navy,
    surfaceVariant = Color(0xFFEDF1F7),
    onSurfaceVariant = Muted,
    outline = Color(0xFFC8D2E0),
    outlineVariant = Hairline,
    error = Color(0xFFB3261E),
    onError = Color.White
)

val HubShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private val AcademicSerif = FontFamily.Serif
private val CleanSans = FontFamily.SansSerif

val HubTypography = Typography(
    displaySmall = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 31.sp),
    headlineSmall = TextStyle(fontFamily = AcademicSerif, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = CleanSans, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = CleanSans, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = CleanSans, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = CleanSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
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