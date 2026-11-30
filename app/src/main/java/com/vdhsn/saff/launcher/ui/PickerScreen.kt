package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.atoms.scrollFade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.molecules.SSearchBar
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.filterApps

/** Full-screen app picker, built only from design system components: Done and the search bar stay pinned above a scrolling grid; tapping a cell sends its [toggle] event, and [selected] cells show a check. Without [canAdd] only selected cells can be tapped (to untick); the rest are dimmed. */
@Composable
fun PickerScreen(selected: Set<AppId>, toggle: (AppId) -> LauncherEvent, state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?, canAdd: Boolean = true) {
    Column(Modifier.fillMaxSize().background(Saffron.colors.surfaceGlassStrong).systemBarsPadding().imePadding().padding(horizontal = Saffron.spacing.xl)) {
        SButton("Done", { onEvent(LauncherEvent.DialogDismissed) }, variant = SButtonVariant.Ghost)
        SSearchBar {
            BasicTextField(
                state.input, { onEvent(LauncherEvent.InputChanged(it)) }, Modifier.fillMaxSize(),
                textStyle = Saffron.typography.body.copy(color = Saffron.colors.textPrimary),
                cursorBrush = SolidColor(Saffron.colors.accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.input.isEmpty()) SText("Search", color = Saffron.colors.textTertiary)
                        field()
                    }
                },
            )
        }
        val matches = remember(state.apps, state.input) { filterApps(state.apps, state.input) }
        if (matches.isEmpty()) SText("No matches", Modifier.padding(vertical = Saffron.spacing.md), color = Saffron.colors.textSecondary)
        val grid = rememberLazyGridState()
        LazyVerticalGrid(GridCells.Adaptive(Saffron.sizes.appIcon * 3 / 2), Modifier.padding(top = Saffron.spacing.sm).scrollFade(grid), grid) {
            items(matches, key = { it.id.toString() }) { app ->
                val enabled = canAdd || app.id in selected
                Box(Modifier.height(appCellHeight()).alpha(if (enabled) 1f else Saffron.effects.disabledAlpha).clickable(enabled = enabled) { onEvent(toggle(app.id)) }) {
                    AppCell(app, loadIcon, Modifier)
                    if (app.id in selected) SIcon(
                        painterResource(R.drawable.saffron_ic_check), null,
                        Modifier.align(Alignment.TopEnd).padding(Saffron.spacing.xs).background(Saffron.colors.accent, Saffron.shapes.pill).padding(Saffron.spacing.xs),
                        tint = Saffron.colors.onAccent, size = Saffron.spacing.lg,
                    )
                }
            }
        }
    }
}
