package com.vdhsn.saff.designsystem.tokens

import androidx.compose.ui.graphics.Color

/** Dark glass surfaces over the wallpaper, with one orange accent. */
data class SaffronColors(
    val surfaceGlass: Color = Color(0x14FFFFFF),
    val surfaceGlassStrong: Color = Color(0x24FFFFFF),
    val surfaceInset: Color = Color(0x40000000),
    val stroke: Color = Color(0x1AFFFFFF),
    val accent: Color = Color(0xFFFF8A2A),
    val accentGlow: Color = Color(0x66FFB066),
    val onAccent: Color = Color(0xFF1A0E02),
    val textPrimary: Color = Color(0xFFFFFFFF),
    val textSecondary: Color = Color(0xB3FFFFFF),
    val textTertiary: Color = Color(0x80FFFFFF),
    val danger: Color = Color(0xFFFF5A5F),
)
