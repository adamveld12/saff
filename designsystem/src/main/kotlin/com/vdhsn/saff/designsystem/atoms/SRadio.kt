package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A round glass dot; selected adds an accent ring, glow and core. */
@Composable
fun SRadio(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val pill = Saffron.shapes.pill
    Box(
        modifier.dimWhen(!enabled).size(Saffron.sizes.icon)
            .then(if (selected && enabled) Modifier.glow(pill) else Modifier)
            .glass(pill, stroke = if (selected) Saffron.colors.accent else Saffron.colors.stroke)
            .selectable(selected, enabled, Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(Saffron.sizes.icon / 2).background(Saffron.colors.accent, pill))
    }
}

@ShowkaseComposable(name = "SRadio", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SRadioStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SRadio(selected = true, onClick = {})
        SRadio(selected = false, onClick = {})
        SRadio(selected = true, onClick = {}, enabled = false)
        SRadio(selected = false, onClick = {}, enabled = false)
    }
}
