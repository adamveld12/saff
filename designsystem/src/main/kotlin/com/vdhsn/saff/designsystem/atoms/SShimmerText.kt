package com.vdhsn.saff.designsystem.atoms

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

private const val BAND = 0.35f
private const val SHIMMER_SPAN = 400f

/** Text in [baseColor] with an accent highlight sweeping across it, for work in progress. */
@Composable
fun SShimmerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Saffron.typography.body,
    baseColor: Color = Saffron.colors.textSecondary,
) {
    val sweep by rememberInfiniteTransition(label = "shimmer").animateFloat(
        -BAND, 1f + BAND, infiniteRepeatable(tween(durationMillis = 1400, easing = LinearEasing), RepeatMode.Restart), label = "sweep",
    )
    val accent = Saffron.colors.accent
    BasicText(
        text, modifier,
        style.copy(
            brush = Brush.linearGradient(
                0f to baseColor, (sweep - BAND / 2).coerceIn(0f, 1f) to baseColor, sweep.coerceIn(0f, 1f) to accent, (sweep + BAND / 2).coerceIn(0f, 1f) to baseColor, 1f to baseColor,
                start = Offset.Zero, end = Offset(SHIMMER_SPAN, 0f),
            ),
        ),
    )
}

@ShowkaseComposable(name = "SShimmerText", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SShimmerTextStates() = PreviewBackdrop {
    Column {
        SShimmerText("Thinking")
        SShimmerText("Thinking", style = Saffron.typography.title)
    }
}
