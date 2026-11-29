package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.PreviewedBy
import com.vdhsn.saff.designsystem.theme.Saffron

@Composable
private fun SDialogPanel(title: String, confirmText: String, onConfirm: () -> Unit, dismissText: String?, onDismiss: () -> Unit, confirmVariant: SButtonVariant, confirmEnabled: Boolean, content: @Composable () -> Unit) {
    val shape = Saffron.shapes.lg
    Column(
        Modifier.fillMaxWidth().background(Saffron.colors.surfaceInset, shape).glass(shape).padding(Saffron.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg),
    ) {
        SText(title, style = Saffron.typography.title)
        content()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm, Alignment.End)) {
            if (dismissText != null) SButton(dismissText, onDismiss, variant = SButtonVariant.Ghost)
            SButton(confirmText, onConfirm, variant = confirmVariant, enabled = confirmEnabled)
        }
    }
}

/** A modal glass panel with a [title], [content] and confirm (and optional dismiss) buttons; use [confirmVariant] Danger for destructive confirms. */
@PreviewedBy("SDialogStates")
@Composable
fun SDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String? = null,
    confirmVariant: SButtonVariant = SButtonVariant.Filled,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit,
) = Dialog(onDismiss) { SDialogPanel(title, confirmText, onConfirm, dismissText, onDismiss, confirmVariant, confirmEnabled, content) }

/** Renders the panel that SDialog shows: a Dialog window does not render in screenshot tests. */
@ShowkaseComposable(name = "SDialog", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SDialogStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SDialogPanel("Rename", "Save", {}, "Cancel", {}, SButtonVariant.Filled, true) { SText("Choose a new label.", color = Saffron.colors.textSecondary) }
        SDialogPanel("Remove app?", "Remove", {}, null, {}, SButtonVariant.Danger, true) { SText("It can be added back later.", color = Saffron.colors.textSecondary) }
    }
}
