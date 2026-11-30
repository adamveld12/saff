package com.vdhsn.saff.designsystem.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SChip
import com.vdhsn.saff.designsystem.atoms.SShimmerText
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** The assistant's reply while it streams: shimmering [thinking] until the first [text] arrives, then that text in the same bubble, with a [stop] chip right beneath. */
@Composable
fun SStreamingMessage(text: AnnotatedString?, thinking: String, stop: String, onStop: () -> Unit, modifier: Modifier = Modifier) =
    SChatBubble(fromUser = false, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
            if (text == null) SShimmerText(thinking) else SText(text)
            SChip(stop, onStop, Modifier.height(Saffron.sizes.touchTarget))
        }
    }

@ShowkaseComposable(name = "SStreamingMessage", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SStreamingMessageStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        SStreamingMessage(null, "Thinking", "Stop", {})
        SStreamingMessage(AnnotatedString("Done, both apps are in your Work drawer and I am still moving the rest"), "Thinking", "Stop", {})
    }
}
