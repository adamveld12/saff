package com.vdhsn.saff.designsystem.tokens

import androidx.compose.ui.graphics.Color

/** Fixed, fairly opaque dark glass surfaces (no blur) over the wallpaper, with one red-orange accent (the saffron stigma). */
data class SaffronColors(
    val surfaceGlass: Color = Color(0xCC15161A),
    val surfaceGlassStrong: Color = Color(0xE6272830),
    /** A faint white frost, lighter than the dark glass. */
    val surfaceGlassLight: Color = Color(0x1FFFFFFF),
    val surfaceInset: Color = Color(0x66000000),
    val stroke: Color = Color(0x1AFFFFFF),
    val accent: Color = Color(0xFFE8452A),
    val accentGlow: Color = Color(0x66FF7A5A),
    val onAccent: Color = Color(0xFF1A0E02),
    val textPrimary: Color = Color(0xFFFFFFFF),
    val textSecondary: Color = Color(0xB3FFFFFF),
    val textTertiary: Color = Color(0x80FFFFFF),
    val danger: Color = Color(0xFFFF5A5F),
    val surfaceToast: Color = Color(0xB3000000),
    /** Behind text and icons that sit straight on the wallpaper. */
    val shadow: Color = Color(0x80000000),
) {
    /** Text colors for a light wallpaper, where white text would vanish. */
    fun onLightWallpaper() = copy(textPrimary = Color.Black, textSecondary = Color(0xB3000000), textTertiary = Color(0x80000000))
}
