package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

@Composable
fun SBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) =
    Row(
        modifier.clickable(role = Role.Button, onClick = onBack).defaultMinSize(minHeight = Saffron.sizes.touchTarget).padding(Saffron.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SIcon(painterResource(R.drawable.saffron_ic_back), null, size = Saffron.sizes.iconSm)
        SText("Back", style = Saffron.typography.label)
    }

@ShowkaseComposable(name = "SBackButton", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SBackButtonStates() = PreviewBackdrop {
    SBackButton({})
}
