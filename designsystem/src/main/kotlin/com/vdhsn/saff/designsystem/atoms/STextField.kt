package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** A glass field whose stroke turns accent when focused and danger on [error]. */
@Composable
fun STextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    error: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    onDone: (() -> Unit)? = null,
) {
    val c = Saffron.colors
    val shape = Saffron.shapes.md
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value, onValueChange,
        modifier.dimWhen(!enabled).fillMaxWidth().glass(shape, stroke = if (error) c.danger else if (focused) c.accent else c.stroke),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = if (onDone != null) KeyboardOptions(imeAction = ImeAction.Done) else KeyboardOptions.Default,
        keyboardActions = KeyboardActions(onDone = onDone?.let { { it() } }),
        textStyle = Saffron.typography.body.copy(color = c.textPrimary),
        cursorBrush = SolidColor(c.accent),
        interactionSource = interaction,
        decorationBox = { inner ->
            Box(
                Modifier.defaultMinSize(minHeight = Saffron.sizes.searchBarHeight)
                    .padding(horizontal = Saffron.spacing.lg)
                    .then(if (singleLine) Modifier else Modifier.padding(vertical = Saffron.spacing.md)),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) SText(placeholder, color = c.textTertiary)
                inner()
            }
        },
    )
}

@ShowkaseComposable(name = "STextField", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun STextFieldStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.md)) {
        STextField("", {}, placeholder = "Placeholder")
        STextField("Typed text", {})
        STextField("Invalid", {}, error = true)
        STextField("Disabled", {}, enabled = false)
    }
}
