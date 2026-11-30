package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.previewAppIcon
import com.vdhsn.saff.designsystem.theme.Saffron

/** One row of equal cells: [count] of them for [apps], which lays out its icons in that width, then with [showAdd] a "+" cell, with the "Add apps" [hint] only while there are no apps. Empty without [showAdd], it still keeps its height. */
@Composable
fun SHotBar(count: Int, showAdd: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier, hint: String = "Add apps", apps: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = Saffron.sizes.appIcon + Saffron.spacing.xs * 2), verticalAlignment = Alignment.CenterVertically) {
        if (count > 0) Box(Modifier.weight(count.toFloat())) { apps() }
        if (showAdd) Column(Modifier.weight(1f).clickable(onClick = onAdd).padding(Saffron.spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
            SIcon(painterResource(R.drawable.saffron_ic_add), "Add apps")
            if (count == 0) SText(hint, style = Saffron.typography.caption)
        }
    }

@ShowkaseComposable(name = "SHotBar", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SHotBarStates() = PreviewBackdrop {
    val icon = previewAppIcon()
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        val cells: @Composable (Int) -> @Composable () -> Unit = { n -> { Row { repeat(n) { SAppCell(icon, "", Modifier.weight(1f), showLabel = false) } } } }
        SHotBar(0, true, {}) {}
        SHotBar(2, true, {}, apps = cells(2))
        SHotBar(5, false, {}, apps = cells(5))
        SHotBar(0, false, {}) {}
    }
}
