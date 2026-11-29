package com.vdhsn.saff.designsystem.organisms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.molecules.SCard
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** What the assistant did: a [title], its [args], then the [result]. A [collapsible] result shows one line until the card is tapped to [expanded]. */
@Composable
fun SToolCard(
    title: String,
    args: List<Pair<String, String>>,
    result: String,
    collapsible: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) = SCard(modifier.clickable(enabled = collapsible, onClick = onToggle)) {
    val secondary = Saffron.colors.textSecondary
    val caption = Saffron.typography.caption
    SText(title, style = Saffron.typography.label)
    args.forEach { (key, value) -> SText("$key: $value", style = caption, color = secondary, maxLines = 3, overflow = TextOverflow.Ellipsis) }
    SText(result, style = caption, color = secondary, maxLines = if (collapsible && !expanded) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
    if (collapsible) SText(if (expanded) "Show less" else "Show more", style = caption, color = Saffron.colors.textTertiary)
}

@ShowkaseComposable(name = "SToolCard", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SToolCardStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        SToolCard("Add app to drawer ×3", listOf("drawer" to "Work", "app" to "Mail, Calendar, Docs"), "Added 3 apps to the Work drawer.", collapsible = false, expanded = false, onToggle = {})
        val long = "Added Mail to the Work drawer. The drawer now holds its apps in the order they were added."
        SToolCard("Add app to drawer", listOf("drawer" to "Work"), long, collapsible = true, expanded = false, onToggle = {})
        SToolCard("Add app to drawer", listOf("drawer" to "Work"), long, collapsible = true, expanded = true, onToggle = {})
    }
}
