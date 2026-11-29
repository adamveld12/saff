package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

@Composable
fun SDivider(modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth().height(Saffron.sizes.strokeWidth).background(Saffron.colors.stroke))

@ShowkaseComposable(name = "SDivider", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SDividerStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SText("Above")
        SDivider()
        SText("Below")
    }
}
