package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val ClipNestPrimary = Color(0xFF1877F2)
val ClipNestBadge = Color(0xFFE41E3F)
val ClipNestDarkSurface = Color(0xFF111827)

@Immutable
data class ClipNestPalette(
  val primaryLight: Color,
  val background: Color,
  val secondary: Color,
  val buttonGray: Color,
  val text: Color,
  val muted: Color,
  val divider: Color,
)

val LightClipNestPalette =
  ClipNestPalette(
    primaryLight = Color(0xFFE7F3FF),
    background = Color(0xFFFFFFFF),
    secondary = Color(0xFFF0F2F5),
    buttonGray = Color(0xFFE4E6EB),
    text = Color(0xFF050505),
    muted = Color(0xFF65676B),
    divider = Color(0xFFE4E6EB),
  )

val DarkClipNestPalette =
  ClipNestPalette(
    primaryLight = Color(0xFF172C4D),
    background = Color(0xFF0E1117),
    secondary = Color(0xFF181E29),
    buttonGray = Color(0xFF242D3D),
    text = Color(0xFFF1F5F9),
    muted = Color(0xFF9AA5B4),
    divider = Color(0xFF273142),
  )

val LocalClipNestPalette = staticCompositionLocalOf { LightClipNestPalette }

val ClipNestPrimaryLight: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.primaryLight

val ClipNestBackground: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.background

val ClipNestSecondary: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.secondary

val ClipNestButtonGray: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.buttonGray

val ClipNestText: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.text

val ClipNestMuted: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.muted

val ClipNestDivider: Color
  @Composable @ReadOnlyComposable get() = LocalClipNestPalette.current.divider
