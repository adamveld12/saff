package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState

/** Full-screen list of the widgets apps offer for [drawerId], built only from design system components; tapping one adds it. */
@Composable
fun WidgetPickerScreen(drawerId: Long, state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    val scrollState = rememberScrollState()
    Column(Modifier.fillMaxSize().background(Saffron.colors.surfaceGlassStrong).systemBarsPadding().padding(horizontal = Saffron.spacing.xl)) {
        SButton("Done", { onEvent(LauncherEvent.DialogDismissed) }, variant = SButtonVariant.Ghost)
        if (state.widgetProviders.isEmpty()) SText("No widgets available", Modifier.padding(vertical = Saffron.spacing.md), color = Saffron.colors.textSecondary)
        Column(Modifier.verticalScroll(scrollState)) {
            state.widgetProviders.forEach {
                SText(it.label, Modifier.fillMaxWidth().clickable { onEvent(LauncherEvent.WidgetPicked(drawerId, it.component)) }.padding(vertical = Saffron.spacing.md))
            }
        }
    }
}
