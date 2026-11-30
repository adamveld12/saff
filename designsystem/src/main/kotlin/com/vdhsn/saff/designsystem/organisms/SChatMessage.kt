package com.vdhsn.saff.designsystem.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.glass
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.PreviewedBy
import com.vdhsn.saff.designsystem.theme.Saffron

/** One chat message in a glass bubble: the user's at the end in strong glass, the assistant's at the start in a borderless white frost. */
@Composable
fun SChatMessage(text: AnnotatedString, fromUser: Boolean, modifier: Modifier = Modifier) =
    SChatBubble(fromUser, modifier) { SText(text) }

/** The bubble frame of [SChatMessage], holding any [content]. */
@PreviewedBy("SChatMessageStates")
@Composable
fun SChatBubble(fromUser: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = if (fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            (if (fromUser) Modifier.padding(start = Saffron.spacing.xxl).glass(Saffron.shapes.lg, fill = Saffron.colors.surfaceGlassStrong)
            else Modifier.padding(end = Saffron.spacing.xxl).glass(Saffron.shapes.lg, fill = Saffron.colors.surfaceGlassLight, stroke = null)).padding(Saffron.spacing.md),
        ) { content() }
    }
}

@ShowkaseComposable(name = "SChatMessage", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SChatMessageStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        SChatMessage(AnnotatedString("Put Mail and Calendar in my Work drawer"), fromUser = true)
        SChatMessage(buildAnnotatedString { append("Done, both apps are in your "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Work") }; append(" drawer.") }, fromUser = false)
    }
}
