package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A small glass pill; [selected] lights its stroke in the accent. Digits line up (tabular) so a changing count does not jiggle. */
@Composable
fun SChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    val c = Saffron.colors
    Row(
        modifier.glass(Saffron.shapes.pill, fill = if (selected) c.surfaceGlassStrong else c.surfaceGlass, stroke = if (selected) c.accent else c.stroke)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .defaultMinSize(minHeight = Saffron.sizes.touchTarget - Saffron.spacing.md)
            .padding(horizontal = Saffron.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SText(text, style = Saffron.typography.caption.copy(fontFeatureSettings = "tnum"), color = if (selected) c.textPrimary else c.textSecondary, maxLines = 1)
    }
}

@ShowkaseComposable(name = "SChip", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SChipStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        SChip("All", {}, selected = true)
        SChip("Apps", {})
        SChip("Assistant", {})
        SChip("Preparing assistant 42%", {})
    }
}
