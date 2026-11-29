package com.vdhsn.saff.designsystem.organisms

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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

/** A saved chat in the history list: its [title] over a [detail] line; tap opens it, long-press deletes it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SHistoryItem(title: String, detail: String, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) =
    SCard(modifier.combinedClickable(onLongClick = onLongClick, onClick = onClick)) {
        SText(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        SText(detail, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
    }

@ShowkaseComposable(name = "SHistoryItem", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SHistoryItemStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        SHistoryItem("Put Mail and Calendar in my Work drawer", "Nov 29 · 4 messages", {}, {})
        SHistoryItem("Hi", "Nov 28 · 1 message", {}, {})
    }
}
