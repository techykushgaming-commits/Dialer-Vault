package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.security.AppThemeMode

private val VaultDarkColorScheme =
  darkColorScheme(
    primary = DarkVaultPalette.tealAccent,
    onPrimary = Color(0xFF04221E),
    primaryContainer = Color(0xFF0F3534),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = DarkVaultPalette.skyAccent,
    onSecondary = Color(0xFF041D2E),
    secondaryContainer = Color(0xFF132D42),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = EmeraldPrimary,
    onTertiary = Color(0xFF032112),
    background = DarkVaultPalette.obsidianBg,
    onBackground = DarkVaultPalette.textPrimary,
    surface = DarkVaultPalette.obsidianBg,
    onSurface = DarkVaultPalette.textPrimary,
    surfaceVariant = DarkVaultPalette.surfaceElevated,
    onSurfaceVariant = DarkVaultPalette.textSecondary,
    surfaceContainerLowest = DarkVaultPalette.dialerBg,
    surfaceContainerLow = DarkVaultPalette.surfaceElevated,
    surfaceContainer = DarkVaultPalette.surfaceElevated,
    surfaceContainerHigh = DarkVaultPalette.surfaceHigher,
    surfaceContainerHighest = Color(0xFF232E3E),
    outline = DarkVaultPalette.outlineSubtle,
    outlineVariant = Color(0xFF1C2532),
    error = RoseDanger,
    onError = Color.White,
    errorContainer = Color(0xFF3E1420),
    onErrorContainer = Color(0xFFFECDD3),
  )

private val VaultLightColorScheme =
  lightColorScheme(
    primary = LightVaultPalette.tealAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF115E59),
    secondary = LightVaultPalette.skyAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = EmeraldPrimary,
    onTertiary = Color(0xFF032112),
    background = LightVaultPalette.obsidianBg,
    onBackground = LightVaultPalette.textPrimary,
    surface = LightVaultPalette.obsidianBg,
    onSurface = LightVaultPalette.textPrimary,
    surfaceVariant = LightVaultPalette.surfaceElevated,
    onSurfaceVariant = LightVaultPalette.textSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightVaultPalette.surfaceElevated,
    surfaceContainer = LightVaultPalette.surfaceElevated,
    surfaceContainerHigh = LightVaultPalette.surfaceHigher,
    surfaceContainerHighest = Color(0xFFDCE6F0),
    outline = LightVaultPalette.outlineSubtle,
    outlineVariant = Color(0xFFE2E8F0),
    error = RoseDanger,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF9F1239),
  )

private val VaultShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun DialerVaultTheme(
  themeMode: AppThemeMode = AppThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      AppThemeMode.DARK -> true
      AppThemeMode.LIGHT -> false
      AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
  val palette = if (useDark) DarkVaultPalette else LightVaultPalette
  val colorScheme = if (useDark) VaultDarkColorScheme else VaultLightColorScheme

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !useDark
      controller.isAppearanceLightNavigationBars = !useDark
    }
  }

  CompositionLocalProvider(LocalVaultPalette provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = VaultShapes,
      content = content,
    )
  }
}
