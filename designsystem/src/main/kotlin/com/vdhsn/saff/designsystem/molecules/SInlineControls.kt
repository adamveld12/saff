package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SSlider
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.SToggle
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** One control of a row. [key] names it in the change callbacks; [label] names it, above a slider and before a switch. New kinds of control are new variants here and a branch in [SInlineControls]. */
sealed interface InlineControl {
    val key: String
    val label: String?

    data class Switch(override val key: String, val checked: Boolean, override val label: String? = null) : InlineControl
    /** [value] is 0..1. */
    data class Slider(override val key: String, val value: Float, override val label: String? = null) : InlineControl
    /** Read-only state shown as text, for what an app cannot change. */
    data class Status(override val key: String, val text: String, override val label: String? = null) : InlineControl
}

/** A slider starts a line; the switches after it share that line, at its trailing edge. */
private fun lines(controls: List<InlineControl>) = controls.fold(emptyList<List<InlineControl>>()) { lines, control ->
    if (control is InlineControl.Slider || lines.isEmpty()) lines + listOf(listOf(control)) else lines.dropLast(1) + listOf(lines.last() + control)
}

/**
 * The controls of a result row, one line per slider, every line centred vertically with one gap between parts and lines.
 * Sliders take the width left; switches and labels keep their size and end at the trailing edge.
 */
@Composable
fun SInlineControls(controls: List<InlineControl>, onSwitch: (key: String, checked: Boolean) -> Unit, onSlider: (key: String, value: Float) -> Unit, modifier: Modifier = Modifier) =
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        lines(controls).forEach { line ->
            // A slider's label sits above it so every slider starts and ends on the same edges; a switch's label sits before it.
            (line.first() as? InlineControl.Slider)?.label?.let { SText(it, style = Saffron.typography.caption) }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Saffron.spacing.sm), Alignment.CenterVertically) {
                if (line.none { it is InlineControl.Slider }) Spacer(Modifier.weight(1f))
                line.forEach { control ->
                    when (control) {
                        is InlineControl.Switch -> {
                            control.label?.let { SText(it, style = Saffron.typography.caption) }
                            SToggle(control.checked, { onSwitch(control.key, it) })
                        }
                        is InlineControl.Slider -> SSlider(control.value, { onSlider(control.key, it) }, Modifier.weight(1f))
                        is InlineControl.Status -> SText(control.text, style = Saffron.typography.caption, maxLines = 1)
                    }
                }
            }
        }
    }

@ShowkaseComposable(name = "SInlineControls", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SInlineControlsStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SInlineControls(listOf(InlineControl.Switch("on", true)), { _, _ -> }, { _, _ -> })
        SInlineControls(listOf(InlineControl.Slider("level", 0.6f), InlineControl.Switch("on", true)), { _, _ -> }, { _, _ -> })
        SInlineControls(listOf(InlineControl.Slider("level", 0.4f), InlineControl.Switch("auto", false, "Auto")), { _, _ -> }, { _, _ -> })
        SInlineControls(listOf(InlineControl.Status("state", "82% · Charging")), { _, _ -> }, { _, _ -> })
        SInlineControls(
            listOf(InlineControl.Slider("a", 0.2f, "Media"), InlineControl.Slider("b", 0.8f, "Ring")),
            { _, _ -> }, { _, _ -> },
        )
    }
}
