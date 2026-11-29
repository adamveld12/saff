package com.vdhsn.saff.designsystem.tokens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class SaffronSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

data class SaffronShapes(
    val radiusSm: Dp = 8.dp,
    val radiusMd: Dp = 12.dp,
    val radiusLg: Dp = 16.dp,
    val sm: RoundedCornerShape = RoundedCornerShape(radiusSm),
    val md: RoundedCornerShape = RoundedCornerShape(radiusMd),
    val lg: RoundedCornerShape = RoundedCornerShape(radiusLg),
    val pill: RoundedCornerShape = CircleShape,
)

/** A soft shadow of [color] spreading [radius]; drawn outside for glows, inside for insets. */
data class Glow(val color: Color, val radius: Dp)

data class SaffronElevation(
    val glowAccent: Glow = Glow(SaffronColors().accentGlow, 12.dp),
    val insetShadow: Glow = Glow(SaffronColors().surfaceInset, 6.dp),
)

data class SaffronSizes(
    val touchTarget: Dp = 48.dp,
    val iconSm: Dp = 22.dp,
    val icon: Dp = 24.dp,
    val appIcon: Dp = 48.dp,
    val searchBarHeight: Dp = 56.dp,
    val strokeWidth: Dp = 1.dp,
    val toggleWidth: Dp = 72.dp,
    val toggleHeight: Dp = 32.dp,
    val sliderTrack: Dp = 6.dp,
    val sliderKnob: Dp = 20.dp,
    val progressStroke: Dp = 3.dp,
)
