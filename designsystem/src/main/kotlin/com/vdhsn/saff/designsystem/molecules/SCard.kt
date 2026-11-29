package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A glass panel for [content]; [highlighted] outlines it in the accent. */
@Composable
fun SCard(modifier: Modifier = Modifier, highlighted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = Saffron.shapes.lg
    Column(
        modifier.fillMaxWidth()
            .glass(shape, stroke = if (highlighted) Saffron.colors.accent else Saffron.colors.stroke)
            .padding(Saffron.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm),
        content = content,
    )
}

@ShowkaseComposable(name = "SCard", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SCardStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SCard {
            SText("Set a timer", style = Saffron.typography.label)
            SText("10 minutes", color = Saffron.colors.textSecondary)
        }
        SCard(highlighted = true) {
            SText("Approve action?", style = Saffron.typography.label)
            SText("Open Settings", color = Saffron.colors.textSecondary)
            SButton("Approve", {})
        }
    }
}
