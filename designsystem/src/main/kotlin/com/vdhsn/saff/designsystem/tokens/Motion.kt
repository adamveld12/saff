package com.vdhsn.saff.designsystem.tokens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class SaffronMotion(
    val shortMillis: Int = 120,
)

data class SaffronEffects(
    /** How far a scrolling list fades out at an edge it can still scroll past. */
    val scrollFade: Dp = 24.dp,
    /** Opacity of a disabled control. */
    val disabledAlpha: Float = 0.4f,
)
