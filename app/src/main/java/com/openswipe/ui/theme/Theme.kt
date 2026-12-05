package com.openswipe.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.openswipe.R

private val Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(6.dp), medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(8.dp), extraLarge = RoundedCornerShape(8.dp),
)

@Composable
fun OpenSwipeTheme(
    wallpaperSurfaces: Boolean = true,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val surface = colorResource(R.color.openswipe_window_surface)
    val brand = (if (darkTheme) DarkPalette else LightPalette).copy(surface = surface, background = surface)
    val scheme = if (wallpaperSurfaces && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        brand.withSurfaces(if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context))
    } else brand
    MaterialTheme(colorScheme = scheme, typography = Typography, shapes = Shapes, content = content)
}

// Wallpaper changes the neutral surfaces and their matching foregrounds, not interaction colors.
private fun ColorScheme.withSurfaces(neutral: ColorScheme) = copy(
    background = neutral.background, onBackground = neutral.onBackground,
    surface = neutral.surface, onSurface = neutral.onSurface,
    surfaceVariant = neutral.surfaceVariant, onSurfaceVariant = neutral.onSurfaceVariant,
    surfaceContainerLowest = neutral.surfaceContainerLowest, surfaceContainerLow = neutral.surfaceContainerLow,
    surfaceContainer = neutral.surfaceContainer, surfaceContainerHigh = neutral.surfaceContainerHigh,
    surfaceContainerHighest = neutral.surfaceContainerHighest, surfaceBright = neutral.surfaceBright,
    surfaceDim = neutral.surfaceDim, outline = neutral.outline, outlineVariant = neutral.outlineVariant,
    inverseSurface = neutral.inverseSurface, inverseOnSurface = neutral.inverseOnSurface,
)
