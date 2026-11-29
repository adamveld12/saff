package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A section label: full-strength, underlined, a step above body text. */
@Composable
fun SSectionHeader(text: String, modifier: Modifier = Modifier) =
    SText(text, modifier.padding(top = Saffron.spacing.lg), style = Saffron.typography.label.copy(textDecoration = TextDecoration.Underline))

@ShowkaseComposable(name = "SSectionHeader", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SSectionHeaderStates() = PreviewBackdrop {
    SSectionHeader("Appearance")
}
