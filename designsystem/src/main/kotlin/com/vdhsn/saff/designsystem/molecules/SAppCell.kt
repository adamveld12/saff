package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.previewAppIcon
import com.vdhsn.saff.designsystem.theme.Saffron

@Composable
private fun AppIcon(icon: ImageBitmap?) {
    val size = Modifier.size(Saffron.sizes.appIcon)
    if (icon != null) Image(icon, null, size) else Spacer(size)
}

/** An icon with its name below, up to two lines; a null [icon] (still loading) leaves its space empty. */
@Composable
fun SAppCell(icon: ImageBitmap?, label: String, modifier: Modifier = Modifier, showLabel: Boolean = true) =
    Column(modifier.padding(Saffron.spacing.xs), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        AppIcon(icon)
        if (showLabel) SText(label, Modifier.padding(top = Saffron.spacing.xs), style = Saffron.typography.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }

/** An icon with its name beside it on one line. */
@Composable
fun SAppRow(icon: ImageBitmap?, label: String, modifier: Modifier = Modifier, showLabel: Boolean = true) =
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AppIcon(icon)
        if (showLabel) SText(label, Modifier.padding(start = Saffron.spacing.lg), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

@ShowkaseComposable(name = "SAppCell", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SAppCellStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        val icon = previewAppIcon()
        SAppCell(icon, "Camera", Modifier.width(Saffron.sizes.appIcon * 3 / 2))
        SAppCell(icon, "A very long application name", Modifier.width(Saffron.sizes.appIcon * 3 / 2))
        SAppCell(icon, "Hidden", Modifier.width(Saffron.sizes.appIcon * 3 / 2), showLabel = false)
        SAppCell(null, "Loading", Modifier.width(Saffron.sizes.appIcon * 3 / 2))
    }
}

@ShowkaseComposable(name = "SAppRow", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SAppRowStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        val icon = previewAppIcon()
        SAppRow(icon, "Camera")
        SAppRow(icon, "Hidden", showLabel = false)
        SAppRow(null, "Loading")
    }
}
