package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val ClipNestLightColorScheme =
  lightColorScheme(
    primary = ClipNestPrimary,
    onPrimary = Color.White,
    primaryContainer = LightClipNestPalette.primaryLight,
    onPrimaryContainer = ClipNestPrimary,
    secondary = LightClipNestPalette.secondary,
    onSecondary = LightClipNestPalette.text,
    secondaryContainer = LightClipNestPalette.secondary,
    onSecondaryContainer = LightClipNestPalette.text,
    background = LightClipNestPalette.background,
    onBackground = LightClipNestPalette.text,
    surface = LightClipNestPalette.background,
    onSurface = LightClipNestPalette.text,
    surfaceVariant = LightClipNestPalette.secondary,
    onSurfaceVariant = LightClipNestPalette.muted,
    outline = LightClipNestPalette.divider,
    error = ClipNestBadge,
    onError = Color.White,
  )

private val ClipNestDarkColorScheme =
  darkColorScheme(
    primary = ClipNestPrimary,
    onPrimary = Color.White,
    primaryContainer = DarkClipNestPalette.primaryLight,
    onPrimaryContainer = Color(0xFF90C2FF),
    secondary = DarkClipNestPalette.secondary,
    onSecondary = DarkClipNestPalette.text,
    secondaryContainer = DarkClipNestPalette.secondary,
    onSecondaryContainer = DarkClipNestPalette.text,
    background = DarkClipNestPalette.background,
    onBackground = DarkClipNestPalette.text,
    surface = DarkClipNestPalette.background,
    onSurface = DarkClipNestPalette.text,
    surfaceVariant = DarkClipNestPalette.secondary,
    onSurfaceVariant = DarkClipNestPalette.muted,
    outline = DarkClipNestPalette.divider,
    error = ClipNestBadge,
    onError = Color.White,
  )

@Composable
fun ClipNestTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val palette = if (darkTheme) DarkClipNestPalette else LightClipNestPalette
  val colorScheme = if (darkTheme) ClipNestDarkColorScheme else ClipNestLightColorScheme

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  CompositionLocalProvider(LocalClipNestPalette provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = ClipNestTypography,
      content = content,
    )
  }
}
