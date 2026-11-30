package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.designsystem.tokens.Glow

/** A translucent surface, with a hairline stroke unless [stroke] is null. */
@Composable
internal fun Modifier.glass(shape: Shape, fill: Color = Saffron.colors.surfaceGlass, stroke: Color? = Saffron.colors.stroke): Modifier =
    background(fill, shape).then(if (stroke != null) Modifier.border(Saffron.sizes.strokeWidth, stroke, shape) else Modifier)

/** A soft light spreading outside [shape]. */
@Composable
internal fun Modifier.glow(shape: Shape, glow: Glow = Saffron.elevation.glowAccent) =
    shadow(glow.radius, shape, ambientColor = glow.color, spotColor = glow.color)

@Composable
internal fun Modifier.dimWhen(disabled: Boolean) = alpha(if (disabled) Saffron.effects.disabledAlpha else 1f)
