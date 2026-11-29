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
    /** Opacity of a disabled control. */
    val disabledAlpha: Float = 0.4f,
)
