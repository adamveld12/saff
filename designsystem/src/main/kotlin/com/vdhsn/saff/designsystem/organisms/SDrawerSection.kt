package com.vdhsn.saff.designsystem.organisms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.molecules.SAppRow
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.previewAppIcon
import com.vdhsn.saff.designsystem.theme.Saffron

/**
 * A titled group of apps that [expanded] shows or hides. With no apps, [empty] shows a hint in place of [content];
 * the caller supplies the hint's gestures through [emptyModifier] and the section's through [modifier].
 */
@Composable
fun SDrawerSection(
    label: String,
    expanded: Boolean,
    empty: Boolean,
    modifier: Modifier = Modifier,
    emptyModifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = Column(modifier) {
    SText(label, Modifier.fillMaxWidth().padding(vertical = Saffron.spacing.md), style = Saffron.typography.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    AnimatedVisibility(expanded) {
        Column {
            if (empty) {
                SText(
                    "No apps — tap to add", emptyModifier.fillMaxWidth().padding(start = Saffron.spacing.lg, top = Saffron.spacing.sm, bottom = Saffron.spacing.lg),
                    style = Saffron.typography.label, color = Saffron.colors.textSecondary,
                )
            }
            content()
        }
    }
}

@ShowkaseComposable(name = "SDrawerSection", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SDrawerSectionStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        val icon = previewAppIcon()
        SDrawerSection("Work", expanded = true, empty = false) {
            Column(Modifier.padding(start = Saffron.spacing.lg), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                SAppRow(icon, "Mail")
                SAppRow(icon, "Calendar")
            }
        }
        SDrawerSection("Empty", expanded = true, empty = true) {}
        SDrawerSection("Collapsed", expanded = false, empty = false) { SAppRow(icon, "Hidden") }
    }
}
