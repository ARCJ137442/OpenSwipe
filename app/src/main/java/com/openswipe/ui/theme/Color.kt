package com.openswipe.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LightPalette = lightColorScheme(
    primary = Color(0xFF146B57), onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F0E4), onPrimaryContainer = Color(0xFF123D32),
    secondary = Color(0xFF486057), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFEBE5), onSecondaryContainer = Color(0xFF273F35),
    tertiary = Color(0xFF3D6478), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8EBF4), onTertiaryContainer = Color(0xFF204354),
    surfaceVariant = Color(0xFFE3EBE7), onSurfaceVariant = Color(0xFF41514B),
    onSurface = Color(0xFF172521), onBackground = Color(0xFF172521),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F4F2),
    surfaceContainer = Color(0xFFEAF0ED), surfaceContainerHigh = Color(0xFFE4EBE7),
    surfaceContainerHighest = Color(0xFFDEE7E2), surfaceBright = Color(0xFFF7F9F8),
    surfaceDim = Color(0xFFD8E2DD), outline = Color(0xFF62736B), outlineVariant = Color(0xFFC3D0C9),
    inverseSurface = Color(0xFF293630), inverseOnSurface = Color(0xFFEDF4F0), inversePrimary = Color(0xFF8DDBBD),
)

internal val DarkPalette = darkColorScheme(
    primary = Color(0xFF8DDBBD), onPrimary = Color(0xFF0D392C),
    primaryContainer = Color(0xFF1B463A), onPrimaryContainer = Color(0xFFBAEED9),
    secondary = Color(0xFFBAD0C5), onSecondary = Color(0xFF263C33),
    secondaryContainer = Color(0xFF344B41), onSecondaryContainer = Color(0xFFD9E9E0),
    tertiary = Color(0xFFA9CBDE), onTertiary = Color(0xFF133648),
    tertiaryContainer = Color(0xFF284C60), onTertiaryContainer = Color(0xFFD9EDF7),
    surfaceVariant = Color(0xFF2B3833), onSurfaceVariant = Color(0xFFC1CEC7),
    onSurface = Color(0xFFE3ECE8), onBackground = Color(0xFFE3ECE8),
    surfaceContainerLowest = Color(0xFF0C1311), surfaceContainerLow = Color(0xFF18211E),
    surfaceContainer = Color(0xFF1D2723), surfaceContainerHigh = Color(0xFF26312D),
    surfaceContainerHighest = Color(0xFF303D37), surfaceBright = Color(0xFF343F3A),
    surfaceDim = Color(0xFF111917), outline = Color(0xFF95A69D), outlineVariant = Color(0xFF46574F),
    inverseSurface = Color(0xFFDDE9E3), inverseOnSurface = Color(0xFF283630), inversePrimary = Color(0xFF146B57),
)
