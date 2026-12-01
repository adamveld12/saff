package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A glass pill for something attached to a message: an image glyph, its [label], and an x that calls [onRemove]. */
@Composable
fun SAttachmentChip(label: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.glass(Saffron.shapes.pill, fill = Saffron.colors.surfaceGlass, stroke = null)
            .defaultMinSize(minHeight = Saffron.sizes.touchTarget - Saffron.spacing.md)
            .padding(start = Saffron.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm),
    ) {
        SIcon(painterResource(R.drawable.saffron_ic_image), null, size = Saffron.sizes.iconSm, tint = Saffron.colors.textSecondary)
        SText(label, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
        SIcon(
            painterResource(R.drawable.saffron_ic_close), "Remove $label",
            Modifier.clickable(role = Role.Button, onClick = onRemove).padding(Saffron.spacing.md),
            size = Saffron.sizes.iconSm, tint = Saffron.colors.textSecondary,
        )
    }
}

@ShowkaseComposable(name = "SAttachmentChip", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SAttachmentChipStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        SAttachmentChip("Photo", {})
        SAttachmentChip("Photo of a very long receipt", {})
    }
}
