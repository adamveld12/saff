package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A how-to in a card: a [title] over its [body], with an optional [illustration] above. */
@Composable
fun STipCard(title: String, body: String, modifier: Modifier = Modifier, illustration: Painter? = null) =
    SCard(modifier) {
        illustration?.let { SIcon(it, null, tint = Saffron.colors.accent) }
        SText(title, style = Saffron.typography.label)
        SText(body, color = Saffron.colors.textSecondary)
    }

@ShowkaseComposable(name = "STipCard", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun STipCardStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        STipCard("See all apps", "Swipe up on the home screen to open every app, then type to search.")
        STipCard("Ask the assistant", "Open search and choose Assistant to make drawers and set timers.", illustration = painterResource(R.drawable.saffron_ic_mic))
    }
}
