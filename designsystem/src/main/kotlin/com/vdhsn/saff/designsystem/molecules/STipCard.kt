package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A how-to in a card: a [title] over its [body]. */
@Composable
fun STipCard(title: String, body: String, modifier: Modifier = Modifier) =
    SCard(modifier) {
        SText(title, style = Saffron.typography.label)
        SText(body, color = Saffron.colors.textSecondary)
    }

@ShowkaseComposable(name = "STipCard", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun STipCardStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        STipCard("See all apps", "Swipe up on the home screen to open every app, then type to search.")
        STipCard("Ask the assistant", "Open search and choose Assistant to make drawers and set timers.")
    }
}
