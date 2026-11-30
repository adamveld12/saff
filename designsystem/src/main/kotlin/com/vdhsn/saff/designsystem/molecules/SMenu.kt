package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.dimWhen
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.PreviewedBy
import com.vdhsn.saff.designsystem.theme.Saffron

/** One action row of an [SMenu]; [danger] tints the label and a not [enabled] row is dimmed and ignores taps. */
data class SMenuItem(val label: String, val onClick: () -> Unit, val danger: Boolean = false, val enabled: Boolean = true)

@Composable
private fun SMenuPanel(title: String?, items: List<SMenuItem>) {
    val shape = Saffron.shapes.lg
    Column(
        Modifier.fillMaxWidth().background(Saffron.colors.surfaceInset, shape).glass(shape).padding(Saffron.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Saffron.spacing.xs),
    ) {
        if (title != null) SText(title, Modifier.padding(Saffron.spacing.sm), style = Saffron.typography.title)
        items.forEach { item ->
            SText(
                item.label,
                Modifier.fillMaxWidth().dimWhen(!item.enabled).clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
                    .padding(horizontal = Saffron.spacing.sm, vertical = Saffron.spacing.md),
                color = if (item.danger) Saffron.colors.danger else Saffron.colors.textPrimary,
            )
        }
    }
}

/** A modal glass popup of action rows with an optional [title], dismissed by tapping outside. */
@PreviewedBy("SMenuStates")
@Composable
fun SMenu(items: List<SMenuItem>, onDismiss: () -> Unit, title: String? = null) =
    Dialog(onDismiss) { SMenuPanel(title, items) }

/** Renders the panel that SMenu shows: a Dialog window does not render in screenshot tests. */
@ShowkaseComposable(name = "SMenu", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SMenuStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SMenuPanel(null, listOf(SMenuItem("New drawer with this app", {}), SMenuItem("Add to drawer…", {})))
        SMenuPanel("Drawer app", listOf(SMenuItem("App info", {}), SMenuItem("Remove from drawer", {}, danger = true), SMenuItem("Add to hot bar", {}, enabled = false)))
    }
}
