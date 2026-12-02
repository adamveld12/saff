package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** The title of a result row at the leading edge and, when there is one, its [status] on the same line at the trailing edge, both on one baseline. */
@Composable
fun SRowTitle(title: String, status: String?, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Saffron.spacing.sm)) {
        SText(title, Modifier.weight(1f).alignByBaseline())
        status?.let { SText(it, Modifier.alignByBaseline(), style = Saffron.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }

@ShowkaseComposable(name = "SRowTitle", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SRowTitleStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SRowTitle("Display", null)
        SRowTitle("Wi-Fi", "On")
        SRowTitle("Battery", "82% · Charging")
        SRowTitle("Bluetooth", "Turning on…")
    }
}
