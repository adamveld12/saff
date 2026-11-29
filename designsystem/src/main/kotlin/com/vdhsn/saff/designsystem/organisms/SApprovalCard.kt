package com.vdhsn.saff.designsystem.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.molecules.SCard
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** Asks before the assistant acts: the [title], the [lines] that say what it would do, then Allow and Cancel. */
@Composable
fun SApprovalCard(title: String, lines: List<String>, onAllow: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) =
    SCard(modifier, highlighted = true) {
        SText(title, style = Saffron.typography.label)
        lines.forEach { SText(it, style = Saffron.typography.caption, color = Saffron.colors.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        Row(Modifier.padding(top = Saffron.spacing.sm), horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
            SButton("Allow", onAllow, Modifier.weight(1f))
            SButton("Cancel", onCancel, Modifier.weight(1f), variant = SButtonVariant.Outlined)
        }
    }

@ShowkaseComposable(name = "SApprovalCard", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SApprovalCardStates() = PreviewBackdrop {
    SApprovalCard("Rename drawer?", listOf("Work → Office", "drawer: Work"), {}, {})
}
