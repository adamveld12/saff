package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

enum class SButtonVariant { Filled, Outlined, Ghost, Danger }

@Composable
fun SButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SButtonVariant = SButtonVariant.Filled,
    enabled: Boolean = true,
) {
    val c = Saffron.colors
    val shape = Saffron.shapes.md
    val surface = when (variant) {
        SButtonVariant.Filled -> Modifier.then(if (enabled) Modifier.glow(shape) else Modifier).background(c.accent, shape)
        SButtonVariant.Outlined -> Modifier.glass(shape)
        SButtonVariant.Ghost, SButtonVariant.Danger -> Modifier
    }
    Row(
        modifier.dimWhen(!enabled).then(surface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = Saffron.sizes.touchTarget)
            .padding(horizontal = Saffron.spacing.xl),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SText(text, style = Saffron.typography.label, color = when (variant) {
            SButtonVariant.Filled -> c.onAccent
            SButtonVariant.Outlined -> c.textPrimary
            SButtonVariant.Ghost -> c.accent
            SButtonVariant.Danger -> c.danger
        })
    }
}

@ShowkaseComposable(name = "SButton", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SButtonStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        SButtonVariant.entries.forEach { variant ->
            Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
                SButton(variant.name, {}, variant = variant)
                SButton("Disabled", {}, variant = variant, enabled = false)
            }
        }
    }
}
