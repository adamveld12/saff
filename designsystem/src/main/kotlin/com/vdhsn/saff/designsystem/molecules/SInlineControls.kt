package com.vdhsn.saff.designsystem.molecules

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SIconButton
import com.vdhsn.saff.designsystem.atoms.SSlider
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.SToggle
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** One control of a row. [key] names it in the change callbacks; [label] names it, above a slider or picker and before a switch. New kinds of control are new variants here and a branch in [SInlineControls]. */
sealed interface InlineControl {
    val key: String
    val label: String?

    data class Switch(override val key: String, val checked: Boolean, override val label: String? = null) : InlineControl
    /** [value] is 0..1; a disabled slider only shows it. */
    data class Slider(override val key: String, val value: Float, override val label: String? = null, val enabled: Boolean = true) : InlineControl
    /** One of [options] is [selected]. */
    data class Picker(override val key: String, val options: List<String>, val selected: Int, override val label: String? = null) : InlineControl
    /** Read-only text on one line, centred and marked with a music note icon at the start, such as the track playing. */
    data class Text(override val key: String, val text: String, override val label: String? = null) : InlineControl
    /** A run of icon buttons on a line of their own, spread evenly across its width; pressing one reports its [InlineButton.id]. */
    data class Buttons(override val key: String, val buttons: List<InlineButton>, override val label: String? = null) : InlineControl
}

enum class InlineIcon { Previous, Play, Pause, Next }

data class InlineButton(val id: String, val icon: InlineIcon, val description: String)

private fun iconOf(icon: InlineIcon) = when (icon) {
    InlineIcon.Previous -> R.drawable.saffron_ic_previous
    InlineIcon.Play -> R.drawable.saffron_ic_play
    InlineIcon.Pause -> R.drawable.saffron_ic_pause
    InlineIcon.Next -> R.drawable.saffron_ic_next
}

private fun startsLine(control: InlineControl) = control !is InlineControl.Switch

/** Everything but a switch starts a line; the switches after it share that line, at its trailing edge. */
private fun lines(controls: List<InlineControl>) = controls.fold(emptyList<List<InlineControl>>()) { lines, control ->
    if (startsLine(control) || lines.isEmpty()) lines + listOf(listOf(control)) else lines.dropLast(1) + listOf(lines.last() + control)
}

/**
 * The controls of a result row, one line per slider, picker, text or run of buttons, every line centred vertically with one gap between parts and lines.
 * [onSliderDone] is called when a touch on a slider ends, so a change that is costly to apply can wait for it.
 * [art] is a square tile at the trailing edge, as tall as all the lines together; without it the lines take the full width.
 * A slider's or picker's label sits above it, so they start and end on the same edges line after line. They take the width left; switches and their labels keep their size and end at the trailing edge.
 */
@Composable
fun SInlineControls(
    controls: List<InlineControl>, onSwitch: (key: String, checked: Boolean) -> Unit, onSlider: (key: String, value: Float) -> Unit, onPick: (key: String, index: Int) -> Unit,
    onButton: (key: String, id: String) -> Unit, modifier: Modifier = Modifier, art: Bitmap? = null, onSliderDone: (key: String) -> Unit = {},
) =
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(Saffron.spacing.md)) {
        // One rhythm: a label sits `xs` above its control, and every line, with its label, sits `md` from the next.
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
            lines(controls).forEach { line ->
                Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.xs)) {
                    // A slider's or picker's label sits above it so every one starts and ends on the same edges; a switch's label sits before it.
                    line.first().takeIf(::startsLine)?.label?.let { SText(it, style = Saffron.typography.caption) }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Saffron.spacing.sm), Alignment.CenterVertically) {
                        if (!startsLine(line.first())) Spacer(Modifier.weight(1f))
                        line.forEach { control ->
                            when (control) {
                                is InlineControl.Switch -> {
                                    control.label?.let { SText(it, style = Saffron.typography.caption) }
                                    SToggle(control.checked, { onSwitch(control.key, it) })
                                }
                                is InlineControl.Slider -> SSlider(control.value, { onSlider(control.key, it) }, Modifier.weight(1f), enabled = control.enabled, compact = true, onValueChangeFinished = { onSliderDone(control.key) })
                                is InlineControl.Picker -> SSegmentedControl(control.options, control.selected, { onPick(control.key, it) }, Modifier.weight(1f))
                                is InlineControl.Text -> Box(Modifier.weight(1f), Alignment.CenterStart) {
                                    SIcon(painterResource(R.drawable.saffron_ic_music_note), null, tint = Saffron.colors.textSecondary, size = Saffron.sizes.iconSm)
                                    // Centred over the full span, with room each side for the note icon.
                                    SText(control.text, Modifier.fillMaxWidth().padding(horizontal = Saffron.sizes.iconSm + Saffron.spacing.sm), Saffron.typography.body.copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                is InlineControl.Buttons -> Row(
                                    // The icons, not their touch targets, are a line's gap from the text above; the buttons spread evenly across the full width.
                                    Modifier.weight(1f).offset(y = (Saffron.sizes.icon - Saffron.sizes.touchTarget) / 2), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                    control.buttons.forEach { SIconButton(painterResource(iconOf(it.icon)), it.description, { onButton(control.key, it.id) }, bare = true) }
                                }
                            }
                        }
                    }
                }
            }
        }
        art?.let {
            // A last line of buttons is laid out as tall as its touch targets, and shifted up by half the slack, so its icons end the whole slack sooner; the tile ends with the icons.
            val tile = Modifier.padding(bottom = if (controls.lastOrNull() is InlineControl.Buttons) Saffron.sizes.touchTarget - Saffron.sizes.icon else 0.dp).fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(Saffron.shapes.md)
            Image(it.asImageBitmap(), null, tile, contentScale = ContentScale.Crop)
        }
    }

@ShowkaseComposable(name = "SInlineControls", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SInlineControlsStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SInlineControls(listOf(InlineControl.Switch("on", true)), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> })
        SInlineControls(listOf(InlineControl.Slider("level", 0.6f), InlineControl.Switch("on", true)), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> })
        SInlineControls(listOf(InlineControl.Slider("level", 0.4f), InlineControl.Switch("auto", false, "Auto")), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> })
        SInlineControls(
            listOf(
                InlineControl.Picker("mode", listOf("Ring", "Vibrate", "Silent"), 1, "Ringer"), InlineControl.Slider("media", 0.2f, "Media"), InlineControl.Slider("ring", 0.8f, "Ring"),
                InlineControl.Slider("alarm", 0.5f, "Alarm"), InlineControl.Slider("notification", 0f, "Notifications"),
            ),
            { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> },
        )
    }
}

/** The Now playing row, without and with artwork; a paused track that its player won't let you seek has a bar that only shows the position. */
@ShowkaseComposable(name = "SInlineControls now playing", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SInlineControlsNowPlayingStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SInlineControls(nowPlaying("Pause", InlineIcon.Pause), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> })
        SInlineControls(nowPlaying("Play", InlineIcon.Play, 0.7f, seekable = false), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> })
        SInlineControls(nowPlaying("Pause", InlineIcon.Pause), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> }, art = previewArt())
        SInlineControls(nowPlaying("Play", InlineIcon.Play, 0.7f, seekable = false), { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> }, art = previewArt())
    }
}

private fun nowPlaying(toggle: String, icon: InlineIcon, seek: Float = 0.35f, seekable: Boolean = true) = listOf(
    InlineControl.Text("track", "Blinding Lights \u2014 The Weeknd"),
    InlineControl.Slider("seek", seek, enabled = seekable),
    InlineControl.Buttons("transport", listOf(InlineButton("previous", InlineIcon.Previous, "Previous"), InlineButton("toggle", icon, toggle), InlineButton("next", InlineIcon.Next, "Next"))),
)

/** A generated cover: a diagonal sweep from the accent to the backdrop. */
@Composable
private fun previewArt(): Bitmap {
    val from = Saffron.colors.accent
    val to = Saffron.colors.surfaceGlassStrong
    return Bitmap.createBitmap(IntArray(64 * 64) { lerp(from, to, (it % 64 + it / 64) / 126f).toArgb() }, 64, 64, Bitmap.Config.ARGB_8888)
}
