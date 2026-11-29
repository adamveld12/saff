package com.vdhsn.saff.designsystem.tokens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.designsystem.theme.SaffronTheme

/** Glass tokens are translucent, so previews sit on a wallpaper-like backdrop. */
@Composable
private fun Backdrop(content: @Composable () -> Unit) = SaffronTheme {
    Box(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF1B3A6B), Color(0xFF8A3D6E)))).padding(Saffron.spacing.lg)) { content() }
}

@ShowkaseComposable(name = "Colors", group = "Tokens")
@Preview(widthDp = 360)
@Composable
fun ColorSwatches() = Backdrop {
    val c = Saffron.colors
    val swatches = listOf(
        "surfaceGlass" to c.surfaceGlass, "surfaceGlassStrong" to c.surfaceGlassStrong, "surfaceInset" to c.surfaceInset, "stroke" to c.stroke,
        "accent" to c.accent, "accentGlow" to c.accentGlow, "onAccent" to c.onAccent, "textPrimary" to c.textPrimary,
        "textSecondary" to c.textSecondary, "textTertiary" to c.textTertiary, "danger" to c.danger,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        swatches.forEach { (name, color) ->
            Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
                Box(Modifier.size(Saffron.sizes.touchTarget).background(color, Saffron.shapes.sm))
                BasicText(name, style = Saffron.typography.body.copy(color = c.textPrimary))
            }
        }
    }
}

@ShowkaseComposable(name = "Type", group = "Tokens")
@Preview(widthDp = 360)
@Composable
fun TypeSwatches() = Backdrop {
    val t = Saffron.typography
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
        listOf("display" to t.display, "title" to t.title, "body" to t.body, "label" to t.label, "caption" to t.caption).forEach { (name, style) ->
            BasicText(name, style = style.copy(color = Saffron.colors.textPrimary))
        }
    }
}
