package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.atoms.scrollFade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.vdhsn.saff.designsystem.atoms.SChip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SIconButton
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.STextField
import com.vdhsn.saff.designsystem.molecules.SBackButton
import com.vdhsn.saff.designsystem.molecules.SCard
import com.vdhsn.saff.designsystem.molecules.SSectionHeader
import com.vdhsn.saff.designsystem.molecules.SSegmentedControl
import com.vdhsn.saff.designsystem.molecules.SSettingControl
import com.vdhsn.saff.designsystem.molecules.SSettingRow
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerAppsEvent
import com.vdhsn.saff.launcher.DrawerContent
import com.vdhsn.saff.launcher.DrawerWidgetsEvent
import com.vdhsn.saff.launcher.WIDGET_ROW_OPTIONS
import com.vdhsn.saff.launcher.widgetLabel
import androidx.compose.foundation.layout.fillMaxWidth
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.MAX_LABEL
import com.vdhsn.saff.launcher.installedApps
import com.vdhsn.saff.launcher.settingsLabelError

/** Full-screen settings of one drawer, built only from design system components; apps are edited in the full-screen picker. */
@Composable
fun DrawerSettingsScreen(drawer: DrawerContent, state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    val scrollState = rememberScrollState()
    val autoScroll = remember { AutoScroll(scrollState) }
    CompositionLocalProvider(LocalAutoScroll provides autoScroll) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            SBackButton({ onEvent(LauncherEvent.BackPressed) })
            Column(
                Modifier.weight(1f).scrollFade(scrollState).onGloballyPositioned { autoScroll.viewport = it.boundsInWindow() }.verticalScroll(scrollState)
                    .padding(horizontal = Saffron.spacing.xl).padding(bottom = Saffron.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg),
            ) {
                val installed = installedApps(drawer, state.apps).associateBy { it.id }
                val error = settingsLabelError(state)
                val save = { if (state.settingsLabel.isNotBlank() && error == null) onEvent(LauncherEvent.SettingsLabelSaved(drawer.id, state.settingsLabel.trim())) }
                SCard {
                    SSectionHeader("Label")
                    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        STextField(state.settingsLabel, { onEvent(LauncherEvent.SettingsLabelChanged(it)) }, Modifier.weight(1f), placeholder = "Label", error = error != null, onDone = save)
                        SIconButton(
                            painterResource(R.drawable.saffron_ic_check), "Save label", save,
                            enabled = state.settingsLabel.isNotBlank() && error == null && state.settingsLabel.trim() != drawer.label,
                        )
                    }
                    (error ?: if (state.settingsLabelTruncated) "Max $MAX_LABEL characters" else null)?.let {
                        SText(it, style = Saffron.typography.caption, color = if (error != null) Saffron.colors.danger else Saffron.colors.textSecondary)
                    }
                }
                SCard {
                    SSectionHeader("Layout")
                    val layouts = DrawerLayout.entries
                    SSegmentedControl(layouts.map { it.name.lowercase().replaceFirstChar(Char::uppercase) }, layouts.indexOf(drawer.layout), { onEvent(LauncherEvent.LayoutChanged(drawer.id, layouts[it])) })
                    SSettingRow("Pin open", SSettingControl.Toggle(drawer.pinned) { onEvent(LauncherEvent.PinnedChanged(drawer.id, it)) })
                    SSettingRow("Show app labels", SSettingControl.Toggle(drawer.showLabels) { onEvent(LauncherEvent.ShowLabelsChanged(drawer.id, it)) })
                }
                SCard {
                    SSectionHeader("Apps")
                    ReorderableGrid(installed.keys.toList(), { _, _ -> }, {}, { onEvent(DrawerAppsEvent.Reorder(drawer.id, it)) }) { id, gestures ->
                        Box {
                            AppCell(installed.getValue(id), loadIcon, gestures)
                            SIcon(
                                painterResource(R.drawable.saffron_ic_close), "Remove from drawer",
                                Modifier.align(Alignment.TopEnd).clickable { onEvent(DrawerAppsEvent.Remove(drawer.id, id)) }.padding(Saffron.spacing.xs),
                                size = Saffron.sizes.iconSm,
                            )
                        }
                    }
                    SButton("Add apps", { onEvent(LauncherEvent.ShowDialog(Dialog.Picker(drawer.id))) }, variant = SButtonVariant.Ghost)
                }
                SCard {
                    SSectionHeader("Quick app")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                        SChip("None", { onEvent(LauncherEvent.QuickAppChanged(drawer.id, null)) }, selected = drawer.quickApp !in installed)
                        installed.values.forEach { SChip(it.label, { onEvent(LauncherEvent.QuickAppChanged(drawer.id, it.id)) }, selected = drawer.quickApp == it.id) }
                    }
                    val caption = listOfNotNull(
                        (if (drawer.pinned) "Tap the drawer's name to open this app." else "Tap the drawer's name, or the closed drawer, to open this app.").takeIf { drawer.quickApp in installed },
                        "Swipe sideways to open or close it.".takeIf { !drawer.pinned },
                    ).joinToString(" ")
                    if (caption.isNotEmpty()) SText(caption, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                }
                SCard {
                    SSectionHeader("Widgets")
                    SSettingRow("Above apps", SSettingControl.Toggle(drawer.widgetsAbove) { onEvent(LauncherEvent.WidgetsAboveChanged(drawer.id, it)) })
                    ReorderableColumn(drawer.widgets.map { it.id }, { _, _ -> }, {}, { onEvent(DrawerWidgetsEvent.Reorder(drawer.id, it)) }) { id, gestures ->
                        val widget = drawer.widgets.first { it.id == id }
                        Column(gestures.fillMaxWidth().padding(vertical = Saffron.spacing.sm), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SText(widgetLabel(state, widget), Modifier.weight(1f))
                                SIcon(
                                    painterResource(R.drawable.saffron_ic_close), "Remove widget",
                                    Modifier.clickable { onEvent(DrawerWidgetsEvent.Remove(drawer.id, id)) }.padding(Saffron.spacing.xs),
                                    size = Saffron.sizes.iconSm,
                                )
                            }
                            SSegmentedControl(
                                WIDGET_ROW_OPTIONS.map { "$it" }, WIDGET_ROW_OPTIONS.indexOf(widget.rows),
                                { onEvent(DrawerWidgetsEvent.SetRows(drawer.id, id, WIDGET_ROW_OPTIONS[it])) },
                            )
                        }
                    }
                    SButton("Add widget", { onEvent(LauncherEvent.ShowDialog(Dialog.WidgetPicker(drawer.id))) }, variant = SButtonVariant.Ghost)
                }
                SButton("Delete drawer", { onEvent(LauncherEvent.ShowDialog(Dialog.ConfirmDelete(drawer.id))) }, variant = SButtonVariant.Danger)
            }
        }
    }
}
