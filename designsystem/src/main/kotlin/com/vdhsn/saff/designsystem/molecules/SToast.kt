package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A short message on a dark pill; the caller positions it through [modifier]. */
@Composable
fun SToast(text: String, modifier: Modifier = Modifier) =
    SText(text, modifier.background(Saffron.colors.surfaceToast, Saffron.shapes.lg).padding(horizontal = Saffron.spacing.lg, vertical = Saffron.spacing.sm))

@ShowkaseComposable(name = "SToast", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SToastStates() = PreviewBackdrop {
    SToast("Added to Work")
}
