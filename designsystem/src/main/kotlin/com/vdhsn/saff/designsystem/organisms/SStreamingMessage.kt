package com.vdhsn.saff.designsystem.organisms

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIconButton
import com.vdhsn.saff.designsystem.atoms.SShimmerText
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** The assistant's reply while it streams: shimmering [thinking] until the first [text] arrives, then that text in the same bubble, with a round stop button ([stop] is its description) at the row's far end. */
@Composable
fun SStreamingMessage(text: AnnotatedString?, thinking: String, stop: String, onStop: () -> Unit, modifier: Modifier = Modifier) =
    Row(modifier, Arrangement.spacedBy(Saffron.spacing.sm), Alignment.CenterVertically) {
        SChatBubble(fromUser = false, Modifier.weight(1f)) {
            val fade = tween<Float>(Saffron.motion.shortMillis)
            Box(Modifier.animateContentSize(tween(Saffron.motion.shortMillis))) {
                Crossfade(text == null, animationSpec = fade) { waiting -> if (waiting || text == null) SShimmerText(thinking) else SText(text) }
            }
        }
        SIconButton(painterResource(R.drawable.saffron_ic_stop), stop, onStop, shape = Saffron.shapes.pill)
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
