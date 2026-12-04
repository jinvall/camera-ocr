package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
  darkColorScheme(
    primary = NightTeal,
    onPrimary = OpticalTealOnContainer,
    primaryContainer = NightTealContainer,
    onPrimaryContainer = NightTealOnContainer,
    secondary = SlateSubtle,
    onSecondary = SlateInk,
    secondaryContainer = NightCardElevated,
    onSecondaryContainer = NightText,
    tertiary = NightAmber,
    onTertiary = StudioAmberOnContainer,
    tertiaryContainer = NightAmberContainer,
    onTertiaryContainer = NightAmberOnContainer,
    error = NightRed,
    onError = StudioRedOnContainer,
    errorContainer = NightRedContainer,
    onErrorContainer = NightRedOnContainer,
    background = NightCanvas,
    onBackground = NightText,
    surface = NightCard,
    onSurface = NightText,
    surfaceVariant = NightCardElevated,
    onSurfaceVariant = NightMuted,
    outline = NightOutline,
    outlineVariant = NightCardElevated,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = OpticalTeal,
    onPrimary = Color.White,
    primaryContainer = OpticalTealContainer,
    onPrimaryContainer = OpticalTealOnContainer,
    secondary = SlateMuted,
    onSecondary = Color.White,
    secondaryContainer = SlateSubtle,
    onSecondaryContainer = SlateInk,
    tertiary = StudioAmber,
    onTertiary = Color.White,
    tertiaryContainer = StudioAmberContainer,
    onTertiaryContainer = StudioAmberOnContainer,
    error = StudioRed,
    onError = Color.White,
    errorContainer = StudioRedContainer,
    onErrorContainer = StudioRedOnContainer,
    background = SlateSurface,
    onBackground = SlateInk,
    surface = PureCard,
    onSurface = SlateInk,
    surfaceVariant = SlateSubtle,
    onSurfaceVariant = SlateMuted,
    outline = SlateOutline,
    outlineVariant = SlateSubtle,
  )

private val LensOcrShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun LensOcrTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = LensOcrTypography,
    shapes = LensOcrShapes,
    content = content,
  )
}
