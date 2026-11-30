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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.molecules.SBackButton
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.pickerProviders

/** Full-screen list of the widgets apps offer for [drawerId], built only from design system components; tapping one adds it. */
@Composable
fun WidgetPickerScreen(drawerId: Long, state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    val scrollState = rememberScrollState()
    val rows = remember(state.widgetProviders, state.apps) { pickerProviders(state) }
    Column(Modifier.fillMaxSize().background(Saffron.colors.surfaceGlassStrong).systemBarsPadding()) {
        SBackButton({ onEvent(LauncherEvent.DialogDismissed) })
        Column(Modifier.weight(1f).scrollFade(scrollState).verticalScroll(scrollState).padding(horizontal = Saffron.spacing.xl)) {
            SText("Add widget", Modifier.padding(bottom = Saffron.spacing.md), style = Saffron.typography.title)
            if (rows.isEmpty()) SText("No widgets available", color = Saffron.colors.textSecondary)
            rows.forEach { (provider, app) ->
                WidgetProviderRow(
                    provider, app, loadIcon,
                    Modifier.fillMaxWidth().clickable { onEvent(LauncherEvent.WidgetPicked(drawerId, provider.component)) }.padding(vertical = Saffron.spacing.sm),
                )
            }
        }
    }
}
