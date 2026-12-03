package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A glass tile in [shape], or just the icon when [bare]; [active] lights the icon in the accent. */
@Composable
fun SIconButton(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    bare: Boolean = false,
    shape: Shape = Saffron.shapes.md,
) {
    Box(
        modifier.dimWhen(!enabled).size(Saffron.sizes.touchTarget)
            .then(if (active && enabled) Modifier.glow(shape) else Modifier)
            .then(if (bare) Modifier else Modifier.glass(shape, stroke = null))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        SIcon(painter, contentDescription, tint = if (active) Saffron.colors.accent else Saffron.colors.textPrimary)
    }
}

@ShowkaseComposable(name = "SIconButton", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SIconButtonStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        SIconButton(painterResource(R.drawable.saffron_ic_mic), "Default", {})
        SIconButton(painterResource(R.drawable.saffron_ic_mic), "Active", {}, active = true)
        SIconButton(painterResource(R.drawable.saffron_ic_mic), "Disabled", {}, enabled = false)
    }
}
