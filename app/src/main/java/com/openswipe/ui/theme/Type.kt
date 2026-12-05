package com.openswipe.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Defaults = Typography()

internal val Typography = Defaults.copy(
    headlineMedium = Defaults.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleLarge = Defaults.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleMedium = Defaults.titleMedium.copy(letterSpacing = 0.sp),
    bodyLarge = Defaults.bodyLarge.copy(letterSpacing = 0.sp),
    bodyMedium = Defaults.bodyMedium.copy(letterSpacing = 0.sp),
    bodySmall = Defaults.bodySmall.copy(letterSpacing = 0.sp),
    labelLarge = Defaults.labelLarge.copy(letterSpacing = 0.sp),
    labelMedium = Defaults.labelMedium.copy(letterSpacing = 0.sp),
    labelSmall = Defaults.labelSmall.copy(letterSpacing = 0.sp),
)
