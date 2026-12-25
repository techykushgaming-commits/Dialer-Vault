package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class VaultPalette(
  val isDark: Boolean,
  val obsidianBg: Color,
  val dialerBg: Color,
  val surfaceElevated: Color,
  val surfaceHigher: Color,
  val surfaceWell: Color,
  val outlineSubtle: Color,
  val navBarBg: Color,
  val bgGradientTop: Color,
  val bgGradientBottom: Color,
  val keypadPressedBg: Color,
  val tealAccent: Color,
  val skyAccent: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
)

// Obsidian Slate & Emerald Glass palette (Dark)
val DarkVaultPalette =
  VaultPalette(
    isDark = true,
    obsidianBg = Color(0xFF0B1016),
    dialerBg = Color(0xFF0C0F14),
    surfaceElevated = Color(0xFF141B24),
    surfaceHigher = Color(0xFF1C2532),
    surfaceWell = Color(0xFF161D28),
    outlineSubtle = Color(0xFF263242),
    navBarBg = Color(0xFF0F161F),
    bgGradientTop = Color(0xFF0D151F),
    bgGradientBottom = Color(0xFF090C10),
    keypadPressedBg = Color(0xFF232D3B),
    tealAccent = Color(0xFF14B8A6),
    skyAccent = Color(0xFF38BDF8),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
  )

// Crisp Daylight Slate palette (Light)
val LightVaultPalette =
  VaultPalette(
    isDark = false,
    obsidianBg = Color(0xFFF3F6FA),
    dialerBg = Color(0xFFF5F8FC),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceHigher = Color(0xFFE7EEF6),
    surfaceWell = Color(0xFFEBF1F7),
    outlineSubtle = Color(0xFFCBD5E1),
    navBarBg = Color(0xFFFFFFFF),
    bgGradientTop = Color(0xFFEBF2F9),
    bgGradientBottom = Color(0xFFF3F6FA),
    keypadPressedBg = Color(0xFFD6E2EE),
    tealAccent = Color(0xFF0F766E),
    skyAccent = Color(0xFF0284C7),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
  )

val LocalVaultPalette = staticCompositionLocalOf { DarkVaultPalette }

val ObsidianBg: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.obsidianBg

val DialerBg: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.dialerBg

val SurfaceElevated: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.surfaceElevated

val SurfaceHigher: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.surfaceHigher

val SurfaceWell: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.surfaceWell

val OutlineSubtle: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.outlineSubtle

val NavBarBg: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.navBarBg

val BgGradientTop: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.bgGradientTop

val BgGradientBottom: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.bgGradientBottom

val KeypadPressedBg: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.keypadPressedBg

val TealAccent: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.tealAccent

val SkyAccent: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.skyAccent

val TextPrimary: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.textPrimary

val TextSecondary: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.textSecondary

val TextMuted: Color
  @Composable @ReadOnlyComposable get() = LocalVaultPalette.current.textMuted

val EmeraldPrimary = Color(0xFF20C97A)
val AmberAccent = Color(0xFFF59E0B)
val RoseDanger = Color(0xFFF43F5E)

// Album card accents
val AlbumAccents =
  listOf(
    Color(0xFF14B8A6),
    Color(0xFF38BDF8),
    Color(0xFF818CF8),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF20C97A),
  )
