package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** An inset ON/OFF pill: the knob sits on one side and the glowing label on the other. */
@Composable
fun SToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Saffron.colors
    val s = Saffron.sizes
    val pill = Saffron.shapes.pill
    val pad = Saffron.spacing.xs
    val glow = Saffron.elevation.glowAccent
    val label = Saffron.typography.micro.let { if (checked) it.copy(shadow = Shadow(glow.color, Offset.Zero, glow.radius.value)) else it }
    Box(
        modifier.dimWhen(!enabled).size(s.toggleWidth, s.toggleHeight)
            .glass(pill, fill = c.surfaceInset)
            .toggleable(checked, enabled, Role.Switch, onValueChange = onCheckedChange)
            .padding(pad),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier.size(s.toggleHeight - pad * 2)
                .then(if (checked && enabled) Modifier.glow(pill) else Modifier)
                .background(if (checked) c.accent else c.surfaceGlassStrong, pill),
        )
        Box(Modifier.padding(horizontal = Saffron.spacing.sm).align(if (checked) Alignment.CenterStart else Alignment.CenterEnd)) {
            SText(if (checked) "ON" else "OFF", style = label, color = if (checked) c.accent else c.textTertiary)
        }
    }
}

@ShowkaseComposable(name = "SToggle", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SToggleStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SToggle(checked = true, onCheckedChange = {})
        SToggle(checked = false, onCheckedChange = {})
        SToggle(checked = true, onCheckedChange = {}, enabled = false)
        SToggle(checked = false, onCheckedChange = {}, enabled = false)
    }
}
