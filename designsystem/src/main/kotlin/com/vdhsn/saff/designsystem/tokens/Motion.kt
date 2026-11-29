package com.vdhsn.saff.designsystem.tokens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class SaffronMotion(
    val shortMillis: Int = 120,
    val mediumMillis: Int = 220,
    val easing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
)

data class SaffronEffects(
    /** How far a scrolling list fades out at an edge it can still scroll past. */
    val scrollFade: Dp = 24.dp,
    /** Wallpaper blur behind glass, in pixels. */
    val blurRadiusPx: Int = 60,
    /** Opacity of the dim over the wallpaper when glass sits on it. */
    val glassDim: Float = 0.5f,
    /** Opacity of a disabled control. */
    val disabledAlpha: Float = 0.4f,
)
