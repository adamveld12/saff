package com.vdhsn.saff.designsystem.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SChip
import com.vdhsn.saff.designsystem.atoms.SShimmerText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** The assistant's pending reply: shimmering [thinking] text in the reply bubble, with a [stop] chip right beneath it. */
@Composable
fun SThinkingMessage(thinking: String, stop: String, onStop: () -> Unit, modifier: Modifier = Modifier) =
    SChatBubble(fromUser = false, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
            SShimmerText(thinking)
            SChip(stop, onStop)
        }
    }

@ShowkaseComposable(name = "SThinkingMessage", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SThinkingMessageStates() = PreviewBackdrop { SThinkingMessage("Thinking", "Stop", {}) }
