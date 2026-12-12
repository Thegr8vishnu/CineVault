package com.cinevault.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF0B100E)
val Surface1 = Color(0xFF141B17)
val Surface2 = Color(0xFF1C2620)
val Surface3 = Color(0xFF28332C)
val Accent = Color(0xFF2FD67B)
val AccentTeal = Color(0xFF1E9E8A)
val Star = Color(0xFFF5C518)
val TextPri = Color(0xFFF2F4F3)
val TextSec = Color(0xFFA9B4AD)
val OutlineSoft = Color(0xFF33413A)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF06110B),
    secondary = AccentTeal,
    onSecondary = Color.White,
    background = Bg,
    onBackground = TextPri,
    surface = Surface1,
    onSurface = TextPri,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSec,
    outline = OutlineSoft,
    error = Color(0xFFF26D6D),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun CineVaultTheme(content: @Composable () -> Unit) {
    // Always dark: this is a cinema library; the reference UI is dark-first.
    isSystemInDarkTheme()
    MaterialTheme(colorScheme = DarkColors, typography = AppTypography, content = content)
}
