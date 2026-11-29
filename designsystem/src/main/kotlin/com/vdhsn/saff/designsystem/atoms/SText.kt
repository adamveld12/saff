package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

@Composable
fun SText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Saffron.typography.body,
    color: Color = Saffron.colors.textPrimary,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) = BasicText(text, modifier, style.copy(color = color), overflow = overflow, maxLines = maxLines)

/** Styled text, e.g. rendered markdown; its own spans (bold, italic) win over [style]. */
@Composable
fun SText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = Saffron.typography.body,
    color: Color = Saffron.colors.textPrimary,
) = BasicText(text, modifier, style.copy(color = color))

@ShowkaseComposable(name = "SText", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun STextStates() = PreviewBackdrop {
    Column {
        SText("Display", style = Saffron.typography.display)
        SText("Title", style = Saffron.typography.title)
        SText("Body primary")
        SText("Body secondary", color = Saffron.colors.textSecondary)
        SText("Body tertiary", color = Saffron.colors.textTertiary)
        SText("Accent label", style = Saffron.typography.label, color = Saffron.colors.accent)
        SText("Error caption", style = Saffron.typography.caption, color = Saffron.colors.danger)
        SText(buildAnnotatedString { append("Styled "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("spans") } })
    }
}
