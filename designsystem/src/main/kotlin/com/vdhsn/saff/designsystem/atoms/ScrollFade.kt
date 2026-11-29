package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.vdhsn.saff.designsystem.tokens.SaffronEffects

/**
 * Fades the content to transparent over [fade] at each edge it can scroll past, so it disappears there instead of being cut off.
 * An edge at the start or end of the content stays sharp.
 */
fun Modifier.scrollFade(state: ScrollableState, fade: Dp = SaffronEffects().scrollFade) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val length = fade.toPx().coerceAtMost(size.height / 2)
        if (state.canScrollBackward) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = length), blendMode = BlendMode.DstIn)
        if (state.canScrollForward) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - length, endY = size.height), blendMode = BlendMode.DstIn)
    }
