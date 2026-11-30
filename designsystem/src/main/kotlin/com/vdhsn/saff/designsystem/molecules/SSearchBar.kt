package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A glass pill, or with [flat] a see-through strip with a full-width bottom line: [leading] glyph, [middle] filling the width, then [trailing] actions. */
@Composable
fun SSearchBar(
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = { SIcon(painterResource(R.drawable.saffron_ic_search), null) },
    trailing: @Composable RowScope.() -> Unit = {},
    flat: Boolean = false,
    middle: @Composable () -> Unit,
) {
    val stroke = Saffron.colors.stroke
    val strokeWidth = Saffron.sizes.strokeWidth
    Row(
        modifier.fillMaxWidth().height(Saffron.sizes.searchBarHeight)
            .then(
                if (flat) Modifier.drawBehind { drawLine(stroke, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth.toPx()) }.padding(horizontal = Saffron.spacing.xl)
                else Modifier.glass(Saffron.shapes.pill).padding(horizontal = Saffron.spacing.lg),
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Box(Modifier.weight(1f).padding(horizontal = Saffron.spacing.md)) { middle() }
        trailing()
    }
}

@ShowkaseComposable(name = "SSearchBar", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SSearchBarStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        SSearchBar { SText("Search apps and the web", color = Saffron.colors.textTertiary) }
        SSearchBar(trailing = { SIcon(painterResource(R.drawable.saffron_ic_mic), "Voice search", tint = Saffron.colors.accent) }) { SText("signal") }
        SSearchBar(flat = true) { SText("Ask the assistant", color = Saffron.colors.textTertiary) }
    }
}
