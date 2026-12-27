package com.cambuzz.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cambuzz.app.R

val Cream = Color(0xFFFBFAF6)
val Yellow = Color(0xFFFFD549)
val YellowSoft = Color(0xFFFFE272)
val Ink = Color(0xFF1F1E1A)
val Muted = Color(0xFF615F58)
val Border = Color(0xFFE4E2DA)
val SoftTint = Color(0xFFF3F1EA)

// Same DM typeface that the web app loads from /font.woff2.
val DM = FontFamily(
    Font(R.font.dm_regular, FontWeight.Normal),
    Font(R.font.dm_medium, FontWeight.Medium),
    Font(R.font.dm_semibold, FontWeight.SemiBold),
    Font(R.font.dm_bold, FontWeight.Bold),
    Font(R.font.dm_extrabold, FontWeight.ExtraBold),
    Font(R.font.dm_black, FontWeight.Black),
)

private val LightColors = lightColorScheme(
    primary = Yellow,
    onPrimary = Ink,
    primaryContainer = YellowSoft,
    onPrimaryContainer = Ink,
    secondary = YellowSoft,
    onSecondary = Ink,
    secondaryContainer = Color(0xFFFFF3C2),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF654194),
    onTertiary = Color.White,
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = SoftTint,
    onSurfaceVariant = Muted,
    outline = Color(0xFFD6D3CB),
    outlineVariant = Border,
    error = Color(0xFFAB3218),
    onError = Color.White,
    surfaceContainer = Color(0xFFF6F4EE),
    surfaceContainerHigh = Color(0xFFF1EFE8),
    surfaceContainerLow = Color(0xFFFAF9F5),
)

private val DarkColors = darkColorScheme(
    primary = Yellow,
    onPrimary = Ink,
    primaryContainer = Color(0xFF4A4020),
    onPrimaryContainer = Color(0xFFFFE9A0),
    secondary = YellowSoft,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF3A3520),
    onSecondaryContainer = Color(0xFFFFE9A0),
    tertiary = Color(0xFFCDB8F5),
    onTertiary = Color(0xFF231437),
    background = Color(0xFF14120F),
    onBackground = Color(0xFFF5F2E9),
    surface = Color(0xFF1E1C18),
    onSurface = Color(0xFFF5F2E9),
    surfaceVariant = Color(0xFF2A2823),
    onSurfaceVariant = Color(0xFFB9B5AA),
    outline = Color(0xFF4A473E),
    outlineVariant = Color(0xFF3B3830),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    surfaceContainer = Color(0xFF1A1815),
    surfaceContainerHigh = Color(0xFF26241F),
    surfaceContainerLow = Color(0xFF181613),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontFamily = DM, fontSize = 37.sp, lineHeight = 41.sp, fontWeight = FontWeight.Black, letterSpacing = (-2.2).sp),
    headlineMedium = TextStyle(fontFamily = DM, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.2).sp),
    headlineSmall = TextStyle(fontFamily = DM, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontFamily = DM, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = DM, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = DM, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = DM, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = DM, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = DM, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = DM, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontFamily = DM, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontFamily = DM, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun isDarkTheme(theme: String): Boolean = theme == "Dark" || (theme == "System" && isSystemInDarkTheme())

@Composable
fun CamBuzzTheme(theme: String, content: @Composable () -> Unit) {
    val dark = isDarkTheme(theme)
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = AppTypography, shapes = AppShapes, content = content)
}
