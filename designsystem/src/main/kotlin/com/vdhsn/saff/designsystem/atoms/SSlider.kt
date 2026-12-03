package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.util.lerp
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** An inset track, an accent fill and a round glowing knob. Touch anywhere on the track to set the value. [compact] is only as tall as the knob in layout, so a label can sit a set gap above it; touches still land within the 48dp minimum touch target Compose gives every pointer input, over the gaps above and below. */
@Composable
fun SSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    compact: Boolean = false,
    /** Called once when a touch that set the value ends. */
    onValueChangeFinished: () -> Unit = {},
) {
    val pill = Saffron.shapes.pill
    val onChange by rememberUpdatedState(onValueChange)
    val onFinished by rememberUpdatedState(onValueChangeFinished)
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(MIN_WEIGHT, 1f - MIN_WEIGHT)
    Box(
        modifier.dimWhen(!enabled).fillMaxWidth().height(if (compact) Saffron.sizes.sliderKnob else Saffron.sizes.touchTarget)
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                val set = { x: Float -> onChange(lerp(valueRange.start, valueRange.endInclusive, (x / size.width).coerceIn(0f, 1f))) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    set(down.position.x)
                    drag(down.id) { set(it.position.x); it.consume() }
                    onFinished()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(Saffron.sizes.sliderTrack).glass(pill, fill = Saffron.colors.surfaceInset))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(fraction).height(Saffron.sizes.sliderTrack).background(Saffron.colors.accent, pill))
            Box(Modifier.size(Saffron.sizes.sliderKnob).then(if (enabled) Modifier.glow(pill) else Modifier).background(Saffron.colors.accent, pill))
            Spacer(Modifier.weight(1f - fraction))
        }
    }
}

private const val MIN_WEIGHT = 0.001f

@ShowkaseComposable(name = "SSlider", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SSliderStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        SSlider(0f, {})
        SSlider(0.6f, {})
        SSlider(1f, {})
        SSlider(0.6f, {}, enabled = false)
    }
}
