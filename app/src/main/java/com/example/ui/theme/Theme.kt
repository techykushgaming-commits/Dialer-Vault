package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VaultDarkColorScheme =
  darkColorScheme(
    primary = TealAccent,
    onPrimary = Color(0xFF04221E),
    primaryContainer = Color(0xFF0F3534),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = SkyAccent,
    onSecondary = Color(0xFF041D2E),
    secondaryContainer = Color(0xFF132D42),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = EmeraldPrimary,
    onTertiary = Color(0xFF032112),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianBg,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = DialerBg,
    surfaceContainerLow = SurfaceElevated,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHigher,
    surfaceContainerHighest = Color(0xFF232E3E),
    outline = OutlineSubtle,
    outlineVariant = Color(0xFF1C2532),
    error = RoseDanger,
    onError = Color.White,
    errorContainer = Color(0xFF3E1420),
    onErrorContainer = Color(0xFFFECDD3),
  )

private val VaultShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun DialerVaultTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = VaultDarkColorScheme,
    typography = AppTypography,
    shapes = VaultShapes,
    content = content,
  )
}
