package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

@Composable
fun SIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Saffron.colors.textPrimary,
    size: Dp = Saffron.sizes.icon,
) = Image(painter, contentDescription, modifier.size(size), colorFilter = ColorFilter.tint(tint))

@ShowkaseComposable(name = "SIcon", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SIconStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SIcon(painterResource(R.drawable.saffron_ic_mic), null)
        SIcon(painterResource(R.drawable.saffron_ic_mic), null, tint = Saffron.colors.accent)
        SIcon(painterResource(R.drawable.saffron_ic_mic), null, tint = Saffron.colors.textTertiary)
        SIcon(painterResource(R.drawable.saffron_ic_mic), null, size = Saffron.sizes.iconSm)
    }
}
