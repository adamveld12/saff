package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A square glass tile that fills with the accent and a check when on. */
@Composable
fun SCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = Saffron.shapes.sm
    Box(
        modifier.dimWhen(!enabled).size(Saffron.sizes.icon)
            .then(if (checked && enabled) Modifier.glow(shape) else Modifier)
            .then(if (checked) Modifier.background(Saffron.colors.accent, shape) else Modifier.glass(shape))
            .toggleable(checked, enabled, Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) SIcon(painterResource(R.drawable.saffron_ic_check), null, tint = Saffron.colors.onAccent, size = Saffron.sizes.iconSm)
    }
}

@ShowkaseComposable(name = "SCheckbox", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SCheckboxStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SCheckbox(checked = true, onCheckedChange = {})
        SCheckbox(checked = false, onCheckedChange = {})
        SCheckbox(checked = true, onCheckedChange = {}, enabled = false)
        SCheckbox(checked = false, onCheckedChange = {}, enabled = false)
    }
}
