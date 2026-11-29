package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** An up chevron, shadowed to read over any wallpaper, above a caption. */
@Composable
fun SSwipeHint(text: String, modifier: Modifier = Modifier) =
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            SIcon(painterResource(R.drawable.saffron_ic_chevron_up), null, Modifier.offset(y = 1.dp).blur(3.dp), tint = Saffron.colors.shadow)
            SIcon(painterResource(R.drawable.saffron_ic_chevron_up), null)
        }
        SText(text, style = Saffron.typography.caption)
    }

@ShowkaseComposable(name = "SSwipeHint", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SSwipeHintStates() = PreviewBackdrop {
    SSwipeHint("Swipe up for all apps")
}
