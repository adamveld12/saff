package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** Equal-width options in an inset glass pill; the selected one is filled with the accent. */
@Composable
fun SSegmentedControl(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Saffron.colors
    val pill = Saffron.shapes.pill
    Row(modifier.fillMaxWidth().glass(pill, fill = c.surfaceInset).padding(Saffron.spacing.xs)) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            Box(
                Modifier.weight(1f).defaultMinSize(minHeight = Saffron.sizes.touchTarget - Saffron.spacing.sm)
                    .then(if (selected) Modifier.background(c.accent, pill) else Modifier)
                    .selectable(selected, role = Role.Tab) { onSelect(i) }
                    .padding(horizontal = Saffron.spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                SText(label, style = Saffron.typography.label, color = if (selected) c.onAccent else c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@ShowkaseComposable(name = "SSegmentedControl", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SSegmentedControlStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        SSegmentedControl(listOf("Dogs", "Cats", "Birds"), 0, {})
        SSegmentedControl(listOf("Dogs", "Cats", "Birds"), 2, {})
        SSegmentedControl(listOf("All", "Apps", "Actions", "Assistant", "History"), 1, {})
        SSegmentedControl(listOf("Stable", "Preview"), 1, {})
    }
}
